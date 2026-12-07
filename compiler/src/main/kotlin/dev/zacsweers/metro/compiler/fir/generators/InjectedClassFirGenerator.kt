// Copyright (C) 2025 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.fir.generators

import dev.zacsweers.metro.compiler.MemberInjectorNames
import dev.zacsweers.metro.compiler.NameAllocator
import dev.zacsweers.metro.compiler.api.fir.metroGeneratedInjectClassData
import dev.zacsweers.metro.compiler.capitalizeUS
import dev.zacsweers.metro.compiler.compat.CompatContext
import dev.zacsweers.metro.compiler.fir.Keys
import dev.zacsweers.metro.compiler.fir.MetroFirTypeResolver
import dev.zacsweers.metro.compiler.fir.MetroFirValueParameter
import dev.zacsweers.metro.compiler.fir.buildHiddenFromObjCAnnotation
import dev.zacsweers.metro.compiler.fir.buildSafeDefaultValueStub
import dev.zacsweers.metro.compiler.fir.buildSimpleAnnotation
import dev.zacsweers.metro.compiler.fir.buildStaticAnnotations
import dev.zacsweers.metro.compiler.fir.callableDeclarations
import dev.zacsweers.metro.compiler.fir.classIds
import dev.zacsweers.metro.compiler.fir.constructType
import dev.zacsweers.metro.compiler.fir.copyTypeParametersFrom
import dev.zacsweers.metro.compiler.fir.findInjectLikeConstructors
import dev.zacsweers.metro.compiler.fir.forOwner
import dev.zacsweers.metro.compiler.fir.hasMetroDefault
import dev.zacsweers.metro.compiler.fir.hasOrigin
import dev.zacsweers.metro.compiler.fir.isAnnotatedInject
import dev.zacsweers.metro.compiler.fir.isAnnotatedWithAny
import dev.zacsweers.metro.compiler.fir.isIde
import dev.zacsweers.metro.compiler.fir.markAsDeprecatedHidden
import dev.zacsweers.metro.compiler.fir.metroFirBuiltIns
import dev.zacsweers.metro.compiler.fir.predicates
import dev.zacsweers.metro.compiler.fir.replaceAnnotationsSafe
import dev.zacsweers.metro.compiler.fir.usesContributionProviderPath
import dev.zacsweers.metro.compiler.mapToArray
import dev.zacsweers.metro.compiler.memoize
import dev.zacsweers.metro.compiler.metroAnnotations
import dev.zacsweers.metro.compiler.newName
import dev.zacsweers.metro.compiler.reportCompilerBug
import dev.zacsweers.metro.compiler.symbols.Symbols
import org.jetbrains.kotlin.compiler.plugin.devkit.typeResolverCompat
import org.jetbrains.kotlin.descriptors.ClassKind
import org.jetbrains.kotlin.descriptors.Visibilities
import org.jetbrains.kotlin.fir.FirSession
import org.jetbrains.kotlin.fir.caches.FirCache
import org.jetbrains.kotlin.fir.caches.firCachesFactory
import org.jetbrains.kotlin.fir.declarations.FirDeclarationOrigin
import org.jetbrains.kotlin.fir.declarations.FirTypeParameter
import org.jetbrains.kotlin.fir.declarations.FirTypeParameterRef
import org.jetbrains.kotlin.fir.declarations.FirValueParameter
import org.jetbrains.kotlin.fir.declarations.builder.buildValueParameterCopy
import org.jetbrains.kotlin.fir.declarations.hasAnnotation
import org.jetbrains.kotlin.fir.declarations.origin
import org.jetbrains.kotlin.fir.declarations.toAnnotationClassIdSafe
import org.jetbrains.kotlin.fir.declarations.utils.isCompanion
import org.jetbrains.kotlin.fir.declarations.utils.isLateInit
import org.jetbrains.kotlin.fir.declarations.utils.isSuspend
import org.jetbrains.kotlin.fir.expressions.FirAnnotation
import org.jetbrains.kotlin.fir.expressions.builder.buildAnnotation
import org.jetbrains.kotlin.fir.expressions.builder.buildAnnotationArgumentMapping
import org.jetbrains.kotlin.fir.expressions.builder.buildLiteralExpression
import org.jetbrains.kotlin.fir.extensions.ExperimentalTopLevelDeclarationsGenerationApi
import org.jetbrains.kotlin.fir.extensions.FirDeclarationGenerationExtension
import org.jetbrains.kotlin.fir.extensions.FirDeclarationPredicateRegistrar
import org.jetbrains.kotlin.fir.extensions.MemberGenerationContext
import org.jetbrains.kotlin.fir.extensions.NestedClassGenerationContext
import org.jetbrains.kotlin.fir.extensions.PluginTypeResolver
import org.jetbrains.kotlin.fir.extensions.predicateBasedProvider
import org.jetbrains.kotlin.fir.plugin.createCompanionObject
import org.jetbrains.kotlin.fir.plugin.createConstructor
import org.jetbrains.kotlin.fir.plugin.createDefaultPrivateConstructor
import org.jetbrains.kotlin.fir.plugin.createMemberFunction as createMemberFunctionNative
import org.jetbrains.kotlin.fir.plugin.createNestedClass
import org.jetbrains.kotlin.fir.plugin.createTopLevelClass
import org.jetbrains.kotlin.fir.resolve.defaultType
import org.jetbrains.kotlin.fir.resolve.getContainingClassSymbol
import org.jetbrains.kotlin.fir.resolve.substitution.ConeSubstitutor
import org.jetbrains.kotlin.fir.resolve.substitution.substitutorByMap
import org.jetbrains.kotlin.fir.resolve.toRegularClassSymbol
import org.jetbrains.kotlin.fir.scopes.impl.toConeType
import org.jetbrains.kotlin.fir.symbols.SymbolInternals
import org.jetbrains.kotlin.fir.symbols.impl.FirClassLikeSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirClassSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirConstructorSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirFieldSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirNamedFunctionSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirPropertySymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirValueParameterSymbol
import org.jetbrains.kotlin.fir.toFirResolvedTypeRef
import org.jetbrains.kotlin.fir.types.FirResolvedTypeRef
import org.jetbrains.kotlin.fir.types.constructClassLikeType
import org.jetbrains.kotlin.fir.types.constructType
import org.jetbrains.kotlin.name.CallableId
import org.jetbrains.kotlin.name.ClassId
import org.jetbrains.kotlin.name.Name
import org.jetbrains.kotlin.name.SpecialNames
import org.jetbrains.kotlin.types.ConstantValueKind

/** Generates factory and membersinjector declarations for `@Inject`-annotated classes. */
internal class InjectedClassFirGenerator(session: FirSession, compatContext: CompatContext) :
  FirDeclarationGenerationExtension(session), CompatContext by compatContext {

  override fun FirDeclarationPredicateRegistrar.registerPredicates() {
    register(session.predicates.injectLikeAnnotationsPredicate)
    session.predicates.topLevelFunctionInjectPredicate?.let { register(it) }
    register(session.predicates.assistedAnnotationPredicate)
    register(session.predicates.hasMemberInjectionsAnnotationPredicate)
    register(session.predicates.exposeImplBindingPredicate)
  }

  private val symbols: FirCache<Unit, Map<ClassId, FirNamedFunctionSymbol>, Nothing?> =
    session.firCachesFactory.createCache { _, _ ->
      val predicate =
        session.predicates.topLevelFunctionInjectPredicate ?: return@createCache emptyMap()
      session.predicateBasedProvider
        .getSymbolsByPredicate(predicate)
        .filterIsInstance<FirNamedFunctionSymbol>()
        .filter { it.callableId.classId == null }
        .associateBy {
          ClassId(it.callableId.packageName, it.callableId.callableName.capitalizeUS())
        }
    }

  /**
   * For top-level `@Inject`-annotated functions we generate synthetic classes.
   *
   * ```
   * @Inject
   * fun App(message: String) {
   *   // ...
   * }
   * ```
   *
   * Will generate
   *
   * ```
   * class App @Inject constructor(private val message: Provider<String>) {
   *   operator fun invoke() {
   *     App(message())
   *   }
   * }
   * ```
   *
   * Annotations and `suspend` modifiers will be copied over as well.
   */
  @ExperimentalTopLevelDeclarationsGenerationApi
  override fun getTopLevelClassIds(): Set<ClassId> {
    if (!session.metroFirBuiltIns.options.enableTopLevelFunctionInjection) return emptySet()
    return symbols.getValue(Unit, null).keys
  }

  @ExperimentalTopLevelDeclarationsGenerationApi
  override fun generateTopLevelClassLikeDeclaration(classId: ClassId): FirClassLikeSymbol<*>? {
    if (!session.metroFirBuiltIns.options.enableTopLevelFunctionInjection) return null
    val function = symbols.getValue(Unit, null).getValue(classId)
    val annotations = function.metroAnnotations(session)
    return createTopLevelClass(classId, Keys.TopLevelInjectFunctionClass) {
        if (function.typeParameterSymbols.isNotEmpty()) {
          for (typeParameter in function.typeParameterSymbols) {
            typeParameter(typeParameter.name, typeParameter.variance, false) {
              for (bound in typeParameter.resolvedBounds) {
                bound { typeParameterRefs ->
                  val boundType = bound.coneType
                  if (typeParameterRefs.isEmpty()) {
                    boundType
                  } else {
                    val substitution = typeParameterRefs.associate { ref ->
                      function.typeParameterSymbols.first { it.name == ref.symbol.name } to
                        ref.symbol.constructType()
                    }
                    val substitutor = substitutorByMap(substitution, session)
                    substitutor.substituteOrSelf(boundType)
                  }
                }
              }
            }
          }
        }
      }
      .apply {
        replaceAnnotationsSafe(
          buildList {
            add(buildInjectAnnotation())
            add(buildInjectedFunctionClassAnnotation(function.callableId))
            buildHiddenFromObjCAnnotation(session)?.let(::add)
            annotations.qualifier?.fir?.let(::add)
            if (annotations.isComposable) {
              add(buildStableAnnotation())
            }
          },
        )
      }
      .symbol
  }

  // TODO Check that the injected-class and provides-factory caches are safe to keep.
  // FIR declaration generation should be side-effect-free.
  //  Or use session.firCachesFactory.createCache?
  private val injectFactoryClassIdsToInjectedClass = mutableMapOf<ClassId, InjectedClass>()
  private val injectFactoryClassIdsToSymbols = mutableMapOf<ClassId, FirClassLikeSymbol<*>>()
  private val membersInjectorClassIdsToInjectedClass = mutableMapOf<ClassId, InjectedClass>()
  private val membersInjectorClassIdsToSymbols = mutableMapOf<ClassId, FirClassLikeSymbol<*>>()

  class InjectedClass(
    val classSymbol: FirClassSymbol<*>,
    var isConstructorInjected: Boolean,
    val constructorParameters: List<MetroFirValueParameter>,
    val isAssistedInject: Boolean,
  ) {
    private val parameterNameAllocator = NameAllocator()
    private val helperNames = MemberInjectorNames()
    // Generated injection methods belong to the class that declares the injected member.
    private var declaredInjectedMembers: Map<Name, List<MetroFirValueParameter>>? = null
    private var parentHasMemberInjections: Boolean? = null
    private var ancestorInjectedMembersPopulated = false

    init {
      // preallocate constructor param names
      constructorParameters.forEach { parameterNameAllocator.reserveName(it.name.asString()) }
    }

    val assistedParameters: List<MetroFirValueParameter> by memoize {
      constructorParameters.filter { it.isAssisted }
    }

    private val injectedMembersParamsByMemberKey =
      LinkedHashMap<Name, List<MetroFirValueParameter>>()
    val injectedMembersParameters: List<MetroFirValueParameter>
      get() = injectedMembersParamsByMemberKey.values.flatten()

    // TODO dedupe keys?
    val allParameters: List<MetroFirValueParameter>
      get() = buildList {
        addAll(constructorParameters)
        addAll(injectedMembersParameters)
      }

    override fun toString(): String {
      return buildString {
        append(classSymbol.classId)
        if (isConstructorInjected) {
          append(" (constructor)")
          if (constructorParameters.isNotEmpty()) {
            append(" constructorParams=")
            append(constructorParameters)
          }
        }
        if (injectedMembersParamsByMemberKey.isNotEmpty()) {
          append(" injectedMembers=")
          append(injectedMembersParamsByMemberKey.keys)
        }
      }
    }

    fun populateDeclaredMemberInjections(
      session: FirSession,
    ): Map<Name, List<MetroFirValueParameter>> {
      val cached = declaredInjectedMembers
      if (cached != null) {
        return cached
      }
      val declared = memberInjections(session, includeSelf = true, includeAncestors = false)
      injectedMembersParamsByMemberKey.putAll(declared)
      declaredInjectedMembers = declared
      return declared
    }

    @OptIn(SymbolInternals::class)
    fun parentClassHasMemberInjections(
      session: FirSession,
      typeResolver: PluginTypeResolver?,
    ): Boolean {
      parentHasMemberInjections?.let {
        return it
      }
      val resolver =
        MetroFirTypeResolver.Factory(session).forOwner(classSymbol, typeResolver) ?: return false

      return classSymbol.fir.superTypeRefs
        .any {
          val resolved =
            if (it is FirResolvedTypeRef) {
              it.coneType
            } else {
              if (session.isIde()) {
                try {
                  resolver.resolveType(it)
                } catch (_: Exception) {
                  // Generic type resolution may fail during IDE indexing because
                  // this isn't a deep resolve
                  return@any false
                }
              } else {
                resolver.resolveType(it)
              }
            }
          val clazz = resolved.toRegularClassSymbol(session) ?: return@any false
          // The registered predicate makes this marker available during supertype resolution.
          clazz.classKind == ClassKind.CLASS &&
            clazz.resolvedCompilerAnnotationsWithClassIds.any { annotation ->
              annotation.toAnnotationClassIdSafe(session) == Symbols.ClassIds.HasMemberInjections
            }
        }
        .also { parentHasMemberInjections = it }
    }

    fun populateAncestorMemberInjections(session: FirSession) {
      if (ancestorInjectedMembersPopulated) return
      val declared = populateDeclaredMemberInjections(session)
      injectedMembersParamsByMemberKey.clear()
      // Put ancestors first
      injectedMembersParamsByMemberKey.putAll(
        memberInjections(session, includeSelf = false, includeAncestors = true),
      )
      injectedMembersParamsByMemberKey.putAll(declared)
      ancestorInjectedMembersPopulated = true
    }

    private fun memberInjections(
      session: FirSession,
      includeSelf: Boolean,
      includeAncestors: Boolean,
    ): Map<Name, List<MetroFirValueParameter>> {
      val members = LinkedHashMap<Name, List<MetroFirValueParameter>>()
      classSymbol
        .callableDeclarations(
          session,
          includeSelf = includeSelf,
          includeAncestors = includeAncestors,
        )
        .filter { callable ->
          if (callable is FirPropertySymbol) {
            if (!(callable.isVar || callable.isLateInit)) {
              return@filter false
            }
          }
          if (callable.isAnnotatedInject(session)) {
            true
          } else if (callable is FirPropertySymbol) {
            callable.backingFieldSymbol?.isAnnotatedInject(session) == true ||
              callable.setterSymbol?.isAnnotatedInject(session) == true
          } else {
            false
          }
        }
        .forEach { injectedMember ->
          when (injectedMember) {
            is FirPropertySymbol -> {
              val propertyName = injectedMember.name
              val setterSymbol = injectedMember.setterSymbol
              val fieldSymbol = injectedMember.backingFieldSymbol
              val param =
                if (setterSymbol != null) {
                  val setterParam = setterSymbol.valueParameterSymbols.single()
                  MetroFirValueParameter(
                    session = session,
                    symbol = setterParam,
                    name = parameterNameAllocator.newName(propertyName),
                    // Resolve qualifier from the property so annotations like @Named
                    // on the property are properly included in the type key.
                    qualifierSource = injectedMember,
                    // The setter's value parameter doesn't carry the property's default
                    // info, so we pass it explicitly from the property symbol.
                    hasDefault = injectedMember.hasMetroDefault(session),
                  )
                } else if (fieldSymbol != null) {
                  MetroFirValueParameter(
                    session = session,
                    symbol = fieldSymbol,
                    name = parameterNameAllocator.newName(propertyName),
                  )
                } else {
                  return@forEach
                }
              members[helperNames.allocate(propertyName)] = listOf(param)
            }
            is FirNamedFunctionSymbol -> {
              val params =
                injectedMember.valueParameterSymbols.map {
                  MetroFirValueParameter(
                    session = session,
                    symbol = it,
                    name = parameterNameAllocator.newName(it.name),
                  )
                }
              members[helperNames.allocate(injectedMember.name)] = params
            }
            // Handle injected fields from java supertypes (i.e. Dagger-processed)
            is FirFieldSymbol -> {
              val isJava = injectedMember.hasOrigin(FirDeclarationOrigin.Java.Library)
              if (!isJava) {
                reportCompilerBug(
                  "Unexpected non-java FIR field ${injectedMember.callableId}. Please report a " +
                    "repro of how this field is set",
                )
              }
              val isDaggerInteropEnabled =
                session.metroFirBuiltIns.options.enableDaggerRuntimeInterop
              if (!isDaggerInteropEnabled) {
                error(
                  "Encountered an injected field from a Java supertype: ${injectedMember.callableId}. " +
                    "However, Dagger interop is disabled, so Metro is unsure what todo about this field.",
                )
              }
              val propertyName = injectedMember.name
              val param =
                MetroFirValueParameter(
                  session = session,
                  symbol = injectedMember,
                  name = parameterNameAllocator.newName(propertyName),
                )
              members[helperNames.allocate(propertyName)] = listOf(param)
            }
          }
        }
      return members
    }
  }

  override fun getNestedClassifiersNames(
    classSymbol: FirClassSymbol<*>,
    context: NestedClassGenerationContext,
  ): Set<Name> {
    return if (
      classSymbol.hasOrigin(
        Keys.InjectConstructorFactoryCompanionDeclaration,
        Keys.MembersInjectorCompanionDeclaration,
      )
    ) {
      // It's a factory's companion object
      emptySet()
    } else if (
      classSymbol.classId.let {
        it in injectFactoryClassIdsToSymbols || it in membersInjectorClassIdsToSymbols
      }
    ) {
      // A generated factory or injector needs a companion object unless it's an object or uses
      // static helpers.
      val generatesStaticHelpers = session.metroFirBuiltIns.options.companionMode.usesStaticHelpers
      if (classSymbol.classKind == ClassKind.OBJECT || generatesStaticHelpers) {
        emptySet()
      } else {
        setOf(SpecialNames.DEFAULT_NAME_FOR_COMPANION_OBJECT)
      }
    } else {
      // Checkers don't run first so we need to do superficial ones here before proceeding
      if (classSymbol.classKind != ClassKind.CLASS) return emptySet()

      val injectedClass =
        if (classSymbol.hasOrigin(Keys.TopLevelInjectFunctionClass)) {
          val function = functionFor(classSymbol.classId)
          val params =
            function.contextParameterSymbols
              .plus(function.valueParameterSymbols)
              .filterNot { it.isAnnotatedWithAny(session, session.classIds.assistedAnnotations) }
              .map { symbol -> MetroFirValueParameter(session, symbol) }
          InjectedClass(classSymbol, true, params, false)
        } else {
          // If the class is annotated with @Inject, look for its primary constructor
          val injectConstructor = classSymbol.findInjectLikeConstructors(session).singleOrNull()
          val params =
            injectConstructor?.constructor?.valueParameterSymbols.orEmpty().map {
              MetroFirValueParameter(session, it)
            }
          val isAssistedInject =
            injectConstructor?.annotation?.toAnnotationClassIdSafe(session) in
              session.classIds.assistedInjectAnnotations || params.any { it.isAssisted }
          InjectedClass(classSymbol, injectConstructor != null, params, isAssistedInject)
        }

      // Ancestors not available at this phase, but we don't need them here anyway
      val declaredInjectedMembers = injectedClass.populateDeclaredMemberInjections(session)

      val classesToGenerate = mutableSetOf<Name>()

      // Skip factory generation when generateContributionProviders is enabled and the class
      // has binding contributions — the contribution provider generates its own provides function
      // and factory. The inject factory would be redundant and leak internal types.
      // @ExposeImplBinding opts out of this skip.
      val skipFactory = classSymbol.usesContributionProviderPath(session)

      val generateHiddenNestedClassesInFir =
        !session.metroFirBuiltIns.options.generateClassesInIr ||
          classSymbol.hasOrigin(Keys.TopLevelInjectFunctionClass)

      if (generateHiddenNestedClassesInFir && injectedClass.isConstructorInjected && !skipFactory) {
        val classId = classSymbol.classId.createNestedClassId(Symbols.Names.MetroFactory)
        injectFactoryClassIdsToInjectedClass[classId] = injectedClass
        classesToGenerate += classId.shortClassName
      }
      if (generateHiddenNestedClassesInFir && declaredInjectedMembers.isNotEmpty()) {
        val classId = classSymbol.classId.createNestedClassId(Symbols.Names.MetroMembersInjector)
        membersInjectorClassIdsToInjectedClass[classId] = injectedClass
        classesToGenerate += classId.shortClassName
      }
      classesToGenerate
    }
  }

  override fun generateNestedClassLikeDeclaration(
    owner: FirClassSymbol<*>,
    name: Name,
    context: NestedClassGenerationContext,
  ): FirClassLikeSymbol<*>? {
    return when (name) {
      SpecialNames.DEFAULT_NAME_FOR_COMPANION_OBJECT -> {
        val companionKey =
          if (owner.hasOrigin(Keys.InjectConstructorFactoryClassDeclaration)) {
            Keys.InjectConstructorFactoryCompanionDeclaration
          } else if (owner.hasOrigin(Keys.MembersInjectorClassDeclaration)) {
            Keys.MembersInjectorCompanionDeclaration
          } else {
            return null
          }
        // It's a factory's companion object, just generate the declaration
        createCompanionObject(owner, companionKey).symbol
      }
      Symbols.Names.MetroFactory -> {
        val classId = owner.classId.createNestedClassId(name)
        val injectedClass = injectFactoryClassIdsToInjectedClass[classId] ?: return null

        // Supertypes are not yet resolved in this phase, so we
        // need to separately check them here
        val parentHasInjections =
          injectedClass.parentClassHasMemberInjections(session, context.typeResolverCompat)

        @OptIn(SymbolInternals::class)
        val classKind =
          if (
            injectedClass.classSymbol.typeParameterSymbols.isEmpty() &&
              injectedClass.allParameters.filterNot { it.isAssisted }.isEmpty() &&
              !parentHasInjections &&
              injectedClass.classSymbol.fir.metroGeneratedInjectClassData?.hasConstructorParams !=
                true
          ) {
            ClassKind.OBJECT
          } else {
            ClassKind.CLASS
          }

        createNestedClass(
            owner,
            name.capitalizeUS(),
            Keys.InjectConstructorFactoryClassDeclaration,
            classKind = classKind,
          ) {
            copyTypeParametersFrom(injectedClass.classSymbol, session)
          }
          .apply {
            markAsDeprecatedHidden(session)
            // Add @AssistedMarker annotation if this is an assisted factory
            if (injectedClass.isAssistedInject) {
              replaceAnnotationsSafe(annotations + buildAssistedMarkerAnnotation())
            }
          }
          .symbol
          .also { injectFactoryClassIdsToSymbols[it.classId] = it }
      }
      Symbols.Names.MetroMembersInjector -> {
        val classId = owner.classId.createNestedClassId(name)
        val injectedClass = membersInjectorClassIdsToInjectedClass[classId] ?: return null

        createNestedClass(owner, name.capitalizeUS(), Keys.MembersInjectorClassDeclaration) {
            copyTypeParametersFrom(injectedClass.classSymbol, session)

            superType { typeParameterRefs ->
              Symbols.ClassIds.MembersInjector.constructClassLikeType(
                arrayOf(owner.constructType(typeParameterRefs)),
              )
            }
          }
          .apply { markAsDeprecatedHidden(session) }
          .symbol
          .also { membersInjectorClassIdsToSymbols[it.classId] = it }
      }
      else -> {
        null
      }
    }
  }

  override fun getCallableNamesForClass(
    classSymbol: FirClassSymbol<*>,
    context: MemberGenerationContext,
  ): Set<Name> {
    if (classSymbol.hasOrigin(Keys.TopLevelInjectFunctionClass)) {
      return setOf(SpecialNames.INIT, Symbols.Names.invoke)
    }

    val isFactoryClass = classSymbol.hasOrigin(Keys.InjectConstructorFactoryClassDeclaration)
    val isObject = classSymbol.classKind == ClassKind.OBJECT
    val isFactoryCreatorClass =
      (isFactoryClass && isObject) ||
        classSymbol.hasOrigin(Keys.InjectConstructorFactoryCompanionDeclaration)
    val isInjectorClass = classSymbol.hasOrigin(Keys.MembersInjectorClassDeclaration)
    val isInjectorCreatorClass = classSymbol.hasOrigin(Keys.MembersInjectorCompanionDeclaration)

    if (!isFactoryClass && !isFactoryCreatorClass && !isInjectorCreatorClass && !isInjectorClass) {
      return emptySet()
    }

    if (isFactoryClass && !isFactoryCreatorClass) {
      // Factory class constructor and invoke() are implemented in IR
      return emptySet()
    }

    val names = mutableSetOf<Name>()

    if (isObject || !isFactoryClass) {
      // Don't add constructors for regular factory classes, they are added in IR
      names += SpecialNames.INIT
    }

    // MembersInjector class
    // MembersInjector companion object
    if (isInjectorCreatorClass) {
      names += Symbols.Names.create
      val targetClass = classSymbol.getContainingClassSymbol()?.classId ?: return emptySet()
      val injectedClass = membersInjectorClassIdsToInjectedClass[targetClass] ?: return emptySet()
      // Only declared members matter here
      names += injectedClass.populateDeclaredMemberInjections(session).keys
    }

    return names
  }

  override fun generateConstructors(context: MemberGenerationContext): List<FirConstructorSymbol> {
    if (context.owner.hasOrigin(Keys.TopLevelInjectFunctionClass)) {
      val function = functionFor(context.owner.classId)
      val nonAssistedParams =
        function.contextParameterSymbols
          .plus(function.valueParameterSymbols)
          .filterNot { it.isAnnotatedWithAny(session, session.classIds.assistedAnnotations) }
          .map { MetroFirValueParameter(session, it) }
      val typeParamSubstitutor = typeParameterSubstitutor(function, context.owner)
      val defaultUsesSuspendProvider = function.isSuspend
      return createConstructor(
          context.owner,
          Keys.Default,
          isPrimary = true,
          generateDelegatedNoArgConstructorCall = true,
        ) {
          visibility = Visibilities.Private
          for (param in nonAssistedParams) {
            valueParameter(
              param.name,
              typeProvider = {
                typeParamSubstitutor.substituteOrSelf(
                  param.factoryProviderType(session, defaultUsesSuspendProvider),
                )
              },
              key = Keys.RegularParameter,
            )
          }
        }
        .apply {
          for ((i, param) in valueParameters.withIndex()) {
            val metroParam = nonAssistedParams[i]
            param.replaceAnnotationsSafe(
              buildList {
                addAll(param.annotations)
                metroParam.contextKey.typeKey.qualifier?.let { add(it.fir) }
              },
            )
          }
        }
        .symbol
        .let(::listOf)
    }

    val constructor =
      if (context.owner.classKind == ClassKind.OBJECT) {
        createDefaultPrivateConstructor(context.owner, Keys.Default)
      } else if (context.owner.hasOrigin(Keys.InjectConstructorFactoryClassDeclaration)) {
        val injectedClass =
          injectFactoryClassIdsToInjectedClass[context.owner.classId] ?: return emptyList()
        injectedClass.populateAncestorMemberInjections(session)
        return emptyList()
      } else if (context.owner.hasOrigin(Keys.MembersInjectorClassDeclaration)) {
        val injectedClass =
          membersInjectorClassIdsToInjectedClass[context.owner.classId] ?: return emptyList()
        injectedClass.populateAncestorMemberInjections(session)
        buildFactoryConstructor(context, null, null, injectedClass.injectedMembersParameters)
      } else {
        return emptyList()
      }
    return listOf(constructor.symbol)
  }

  override fun generateFunctions(
    callableId: CallableId,
    context: MemberGenerationContext?,
  ): List<FirNamedFunctionSymbol> {
    val nonNullContext = context ?: return emptyList()

    if (nonNullContext.owner.hasOrigin(Keys.TopLevelInjectFunctionClass)) {
      check(callableId.callableName == Symbols.Names.invoke)
      val function = symbols.getValue(Unit, null).getValue(context.owner.classId)
      val typeParamSubstitutor = typeParameterSubstitutor(function, nonNullContext.owner)
      return createMemberFunctionNative(
          nonNullContext.owner,
          Keys.TopLevelInjectFunctionClassFunction,
          callableId.callableName,
          returnTypeProvider = { it: List<FirTypeParameter> ->
            typeParamSubstitutor.substituteOrSelf(function.resolvedReturnType)
          },
          config = {
            status {
              isOperator = true
              isSuspend = function.isSuspend
            }

            for (param in function.valueParameterSymbols) {
              if (!param.isAnnotatedWithAny(session, session.classIds.assistedAnnotations)) {
                continue
              }
              valueParameter(
                param.name,
                typeProvider = { typeParamSubstitutor.substituteOrSelf(param.resolvedReturnType) },
                key = Keys.RegularParameter,
                hasDefaultValue = param.hasDefaultValue,
              )
            }
          },
        )
        .apply {
          for (param in valueParameters) {
            if (param.defaultValue != null) {
              param.replaceDefaultValue(buildSafeDefaultValueStub(session))
            }
          }
          // TODO this is ugly but there's no API on SimpleFunctionBuildingContext
          val contextParams = mutableListOf<FirValueParameter>()
          for (original in function.contextParameterSymbols) {
            if (!original.isAnnotatedWithAny(session, session.classIds.assistedAnnotations)) {
              continue
            }
            @OptIn(SymbolInternals::class)
            contextParams +=
              // Force a resolved type ref. The source context param can still be at
              // ANNOTATION_ARGUMENTS under LL FIR, in which case its returnTypeRef would be a
              // FirUserTypeRef and break later argument resolution.
              buildValueParameterCopy(
                  original.fir,
                ) // Force a resolved type ref. The source context param can still be at
                // ANNOTATION_ARGUMENTS under LL FIR, in which case its returnTypeRef would be a
                // FirUserTypeRef and break later argument resolution.
                {
                  name = original.name
                  origin = Keys.RegularParameter.origin
                  symbol = FirValueParameterSymbol()
                  containingDeclarationSymbol = this@apply.symbol
                  // Force a resolved type ref. The source context param can still be at
                  // ANNOTATION_ARGUMENTS under LL FIR, in which case its returnTypeRef would be a
                  // FirUserTypeRef and break later argument resolution.
                  returnTypeRef = original.resolvedReturnTypeRef
                }
                .apply { replaceAnnotationsSafe(original.annotations) }
          }
          replaceContextParameters(contextParams)
          if (function.hasAnnotation(Symbols.ClassIds.Composable, session)) {
            replaceAnnotationsSafe(
              listOf(buildComposableAnnotation(), buildNonRestartableAnnotation()),
            )
          }
        }
        .let { (it.symbol as FirNamedFunctionSymbol).let(::listOf) }
    }

    val targetClass =
      if (nonNullContext.owner.isCompanion) {
        nonNullContext.owner.getContainingClassSymbol() ?: return emptyList()
      } else {
        nonNullContext.owner
      }
    val targetClassId = targetClass.classId

    val functions = mutableListOf<FirNamedFunctionSymbol>()
    if (targetClass.hasOrigin(Keys.InjectConstructorFactoryClassDeclaration)) {
      val injectedClass = injectFactoryClassIdsToInjectedClass[targetClassId] ?: return emptyList()

      injectedClass.populateAncestorMemberInjections(session)
      // Rest is generated in IR
    } else if (targetClass.hasOrigin(Keys.MembersInjectorClassDeclaration)) {
      val injectedClass =
        membersInjectorClassIdsToInjectedClass[targetClassId] ?: return emptyList()
      injectedClass.populateAncestorMemberInjections(session)
      functions +=
        when (callableId.callableName) {
          Symbols.Names.create -> {
            buildFactoryCreateFunction(
              nonNullContext,
              {
                val targetClassType =
                  injectedClass.classSymbol.constructType(
                    it.mapToArray(FirTypeParameterRef::toConeType),
                  )
                Symbols.ClassIds.MembersInjector.constructClassLikeType(arrayOf(targetClassType))
              },
              null,
              null,
              injectedClass.injectedMembersParameters,
            )
          }
          else -> {
            val parameters =
              injectedClass.populateDeclaredMemberInjections(session)[callableId.callableName]
                ?: return emptyList()

            // It's a member injector name
            // Or should this be instance?

            // Add its parameters
            // Add any type args if necessary
            createMemberFunctionNative(
                owner

                // Add instance param
                = nonNullContext.owner,
                key = Keys.MembersInjectorStaticInjectFunction,
                name = callableId.callableName,
                returnType = session.builtinTypes.unitType.coneType,
                // Or should this be instance?

                // Add its parameters
                // Add any type args if necessary
                config

                // Add instance param
                = { // Add any type args if necessary
                  copyTypeParametersFrom(injectedClass.classSymbol, session)

                  // Add instance param
                  valueParameter(
                    Symbols.Names.instance,
                    typeProvider = injectedClass.classSymbol::constructType,
                    key = Keys.RegularParameter, // Or should this be instance?
                  )

                  val classTypeParamsByName =
                    injectedClass.classSymbol.typeParameterSymbols.associateBy { it.name }

                  // Add its parameters
                  for (param in parameters) {
                    valueParameter(
                      param.name,
                      typeProvider = { typeParameters ->
                        val resolvedType = param.symbol.resolvedReturnType
                        if (typeParameters.isEmpty()) {
                          resolvedType
                        } else {
                          val substitutor =
                            substitutorByMap(
                              typeParameters.associate {
                                classTypeParamsByName.getValue(it.symbol.name) to
                                  it.symbol.constructType()
                              },
                              session,
                            )
                          substitutor.substituteOrSelf(resolvedType)
                        }
                      },
                      key = Keys.RegularParameter,
                    )
                  }
                },
              )
              .apply {
                // Mark the instance parameter as assisted since this is always provided at runtime
                valueParameters[0].apply {
                  replaceAnnotationsSafe(annotations + buildAssistedAnnotation())
                }
                val staticAnnotations = buildStaticAnnotations(session)
                if (staticAnnotations.isNotEmpty()) {
                  replaceAnnotationsSafe(annotations + staticAnnotations)
                }
              }
              .symbol as FirNamedFunctionSymbol
          }
        }
    }
    return functions
  }

  /**
   * Creates a substitutor that remaps type parameter references from the original [function] to the
   * generated [classSymbol]'s type parameters (matched by name).
   */
  private fun typeParameterSubstitutor(
    function: FirNamedFunctionSymbol,
    classSymbol: FirClassSymbol<*>,
  ): ConeSubstitutor {
    val functionTypeParams = function.typeParameterSymbols
    if (functionTypeParams.isEmpty()) return ConeSubstitutor.Empty
    val classTypeParamsByName = classSymbol.typeParameterSymbols.associateBy { it.name }
    return substitutorByMap(
      functionTypeParams.associate { funcTypeParam ->
        funcTypeParam to classTypeParamsByName.getValue(funcTypeParam.name).constructType()
      },
      session,
    )
  }

  private fun functionFor(classId: ClassId) =
    functionForOrNullable(classId) ?: reportCompilerBug("No injected function for $classId")

  private fun functionForOrNullable(classId: ClassId) = symbols.getValue(Unit, null)[classId]

  private fun buildInjectAnnotation(): FirAnnotation {
    return buildSimpleAnnotation { session.metroFirBuiltIns.injectClassSymbol }
  }

  private fun buildAssistedAnnotation(): FirAnnotation {
    return buildSimpleAnnotation { session.metroFirBuiltIns.assistedClassSymbol }
  }

  private fun buildAssistedMarkerAnnotation(): FirAnnotation {
    return buildSimpleAnnotation { session.metroFirBuiltIns.assistedMarkerClassSymbol }
  }

  private fun buildComposableAnnotation(): FirAnnotation {
    return buildSimpleAnnotation { session.metroFirBuiltIns.composableClassSymbol }
  }

  private fun buildStableAnnotation(): FirAnnotation {
    return buildSimpleAnnotation { session.metroFirBuiltIns.stableClassSymbol }
  }

  private fun buildNonRestartableAnnotation(): FirAnnotation {
    return buildSimpleAnnotation { session.metroFirBuiltIns.nonRestartableComposable }
  }

  private fun buildInjectedFunctionClassAnnotation(callableId: CallableId): FirAnnotation {
    return buildAnnotation {
      val anno = session.metroFirBuiltIns.injectedFunctionClassClassSymbol

      annotationTypeRef = anno.defaultType().toFirResolvedTypeRef()

      argumentMapping = buildAnnotationArgumentMapping {
        mapping[Name.identifier("callableName")] =
          buildLiteralExpression(
            source = null,
            kind = ConstantValueKind.String,
            value = callableId.callableName.asString(),
            annotations = null,
            setType = true,
            prefix = null,
          )
      }
    }
  }
}
