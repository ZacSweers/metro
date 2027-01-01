// Copyright (C) 2025 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.fir.generators

import com.intellij.openapi.progress.ProcessCanceledException
import dev.zacsweers.metro.compiler.MemberInjectorNames
import dev.zacsweers.metro.compiler.MetroIds
import dev.zacsweers.metro.compiler.NameAllocator
import dev.zacsweers.metro.compiler.api.fir.metroGeneratedInjectClassData
import dev.zacsweers.metro.compiler.capitalizeUS
import dev.zacsweers.metro.compiler.compat.CompatTypeResolver
import dev.zacsweers.metro.compiler.fir.FunctionInputNames
import dev.zacsweers.metro.compiler.fir.Keys
import dev.zacsweers.metro.compiler.fir.MetroFirTypeResolver
import dev.zacsweers.metro.compiler.fir.MetroFirValueParameter
import dev.zacsweers.metro.compiler.fir.annotationsIn
import dev.zacsweers.metro.compiler.fir.buildHiddenFromObjCAnnotation
import dev.zacsweers.metro.compiler.fir.buildSafeDefaultValueStub
import dev.zacsweers.metro.compiler.fir.buildSimpleAnnotation
import dev.zacsweers.metro.compiler.fir.buildStaticAnnotations
import dev.zacsweers.metro.compiler.fir.callableDeclarations
import dev.zacsweers.metro.compiler.fir.classIds
import dev.zacsweers.metro.compiler.fir.cliCached
import dev.zacsweers.metro.compiler.fir.compatContext
import dev.zacsweers.metro.compiler.fir.constructType
import dev.zacsweers.metro.compiler.fir.copyTypeParametersFrom
import dev.zacsweers.metro.compiler.fir.findInjectLikeConstructors
import dev.zacsweers.metro.compiler.fir.firValues
import dev.zacsweers.metro.compiler.fir.forOwner
import dev.zacsweers.metro.compiler.fir.hasMetroDefault
import dev.zacsweers.metro.compiler.fir.hasOrigin
import dev.zacsweers.metro.compiler.fir.injectedFunctionSource
import dev.zacsweers.metro.compiler.fir.isAnnotatedInject
import dev.zacsweers.metro.compiler.fir.isAnnotatedWithAny
import dev.zacsweers.metro.compiler.fir.isCli
import dev.zacsweers.metro.compiler.fir.isCompanion
import dev.zacsweers.metro.compiler.fir.isIde
import dev.zacsweers.metro.compiler.fir.isLateInit
import dev.zacsweers.metro.compiler.fir.isSuspend
import dev.zacsweers.metro.compiler.fir.markAsDeprecatedHidden
import dev.zacsweers.metro.compiler.fir.metroFirBuiltIns
import dev.zacsweers.metro.compiler.fir.predicates
import dev.zacsweers.metro.compiler.fir.rawStatusCompat
import dev.zacsweers.metro.compiler.fir.replaceAnnotationsSafe
import dev.zacsweers.metro.compiler.fir.usesContributionProviderPath
import dev.zacsweers.metro.compiler.fir.visibility
import dev.zacsweers.metro.compiler.mapToArray
import dev.zacsweers.metro.compiler.metroAnnotations
import dev.zacsweers.metro.compiler.newName
import dev.zacsweers.metro.compiler.reportCompilerBug
import kotlin.coroutines.cancellation.CancellationException
import org.jetbrains.kotlin.descriptors.ClassKind
import org.jetbrains.kotlin.descriptors.Visibilities
import org.jetbrains.kotlin.fir.FirSession
import org.jetbrains.kotlin.fir.caches.FirCache
import org.jetbrains.kotlin.fir.caches.firCachesFactory
import org.jetbrains.kotlin.fir.declarations.FirDeclarationOrigin
import org.jetbrains.kotlin.fir.declarations.FirTypeParameterRef
import org.jetbrains.kotlin.fir.declarations.FirValueParameter
import org.jetbrains.kotlin.fir.declarations.hasAnnotation
import org.jetbrains.kotlin.fir.declarations.origin
import org.jetbrains.kotlin.fir.declarations.toAnnotationClassIdSafe
import org.jetbrains.kotlin.fir.expressions.FirAnnotation
import org.jetbrains.kotlin.fir.expressions.builder.buildAnnotation
import org.jetbrains.kotlin.fir.expressions.builder.buildAnnotationArgumentMapping
import org.jetbrains.kotlin.fir.expressions.builder.buildLiteralExpression
import org.jetbrains.kotlin.fir.extensions.ExperimentalTopLevelDeclarationsGenerationApi
import org.jetbrains.kotlin.fir.extensions.FirDeclarationGenerationExtension
import org.jetbrains.kotlin.fir.extensions.FirDeclarationPredicateRegistrar
import org.jetbrains.kotlin.fir.extensions.MemberGenerationContext
import org.jetbrains.kotlin.fir.extensions.NestedClassGenerationContext
import org.jetbrains.kotlin.fir.extensions.predicateBasedProvider
import org.jetbrains.kotlin.fir.moduleData
import org.jetbrains.kotlin.fir.plugin.createCompanionObject
import org.jetbrains.kotlin.fir.plugin.createConstructor
import org.jetbrains.kotlin.fir.plugin.createDefaultPrivateConstructor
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
import org.jetbrains.kotlin.fir.types.typeContext
import org.jetbrains.kotlin.fir.types.withNullability
import org.jetbrains.kotlin.name.CallableId
import org.jetbrains.kotlin.name.ClassId
import org.jetbrains.kotlin.name.Name
import org.jetbrains.kotlin.name.SpecialNames
import org.jetbrains.kotlin.platform.jvm.isJvm
import org.jetbrains.kotlin.types.ConstantValueKind

internal val FirNamedFunctionSymbol.injectedFunctionClassId: ClassId
  get() = ClassId(callableId.packageName, callableId.callableName.capitalizeUS())

/** Generates factory and membersinjector declarations for `@Inject`-annotated classes. */
internal class InjectedClassFirGenerator(session: FirSession) :
  FirDeclarationGenerationExtension(session) {

  override fun FirDeclarationPredicateRegistrar.registerPredicates() {
    register(session.predicates.injectLikeAnnotationsPredicate)
    session.predicates.topLevelFunctionInjectPredicate?.let { register(it) }
    register(session.predicates.assistedAnnotationPredicate)
    register(session.predicates.hasMemberInjectionsAnnotationPredicate)
    register(session.predicates.exposeImplBindingPredicate)
  }

  // A class and its members need the same function even if a later IDE query sees fewer symbols.
  private val functionsByClassId = session.firValues<ClassId, FirNamedFunctionSymbol>()

  private val functionClassIds by session.cliCached {
    val predicate = session.predicates.topLevelFunctionInjectPredicate
    if (predicate == null) {
      emptySet()
    } else {
      val functions =
        session.predicateBasedProvider
          .getSymbolsByPredicate(predicate)
          .filterIsInstance<FirNamedFunctionSymbol>()
          .filter { it.callableId.classId == null }
          .associateBy { it.injectedFunctionClassId }

      for ([classId, function] in functions) {
        functionsByClassId.getValue(classId, function)
      }

      functions.keys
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
    if (!session.metroFirBuiltIns.options.enableTopLevelFunctionInjection) {
      return emptySet()
    }

    return functionClassIds
  }

  @ExperimentalTopLevelDeclarationsGenerationApi
  override fun generateTopLevelClassLikeDeclaration(classId: ClassId): FirClassLikeSymbol<*>? {
    if (!session.metroFirBuiltIns.options.enableTopLevelFunctionInjection) {
      return null
    }

    val function = functionsByClassId.getValueIfComputed(classId) ?: return null
    val annotations = function.metroAnnotations(session)
    val contributions =
      function.annotationsIn(session, session.classIds.functionContributionAnnotations).toList()
    return createTopLevelClass(classId, Keys.TopLevelInjectFunctionClass) {
        if (
          contributions.isNotEmpty() &&
            function.rawStatusCompat(session).visibility == Visibilities.Internal
        ) {
          visibility = Visibilities.Internal
        }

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
        injectedFunctionSource = function
        replaceAnnotationsSafe(
          session,
          buildList {
            add(buildInjectAnnotation())
            add(buildInjectedFunctionClassAnnotation(function.callableId))
            buildHiddenFromObjCAnnotation(session)?.let(::add)
            addAll(contributions)
            annotations.qualifier?.fir?.let(::add)

            if (annotations.isComposable) {
              add(buildStableAnnotation())
            }
          },
        )
      }
      .symbol
  }

  private val injectedClasses = session.firValues<ClassId, InjectedClass>()

  // The constructor and create() must agree on inherited parameters once supertypes resolve.
  private val memberParameters: FirCache<InjectedClass, List<MetroFirValueParameter>, Nothing?> =
    session.firCachesFactory.createCache { injectedClass, _ ->
      injectedClass.memberParameters(session)
    }

  /** Only declared members are visible when FIR asks for nested class names. */
  class InjectedClass(
    session: FirSession,
    val classSymbol: FirClassSymbol<*>,
    val isConstructorInjected: Boolean,
    val constructorParameters: List<MetroFirValueParameter>,
    val isAssistedInject: Boolean,
  ) {
    val declaredInjectedMembers = memberInjections(session, includeSelf = true)

    val hasDependencies: Boolean
      get() =
        constructorParameters.any { !it.isAssisted } ||
          declaredInjectedMembers.values.any { params -> params.any { !it.isAssisted } }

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
        if (declaredInjectedMembers.isNotEmpty()) {
          append(" injectedMembers=")
          append(declaredInjectedMembers.keys)
        }
      }
    }

    /** Only a factory without type parameters or dependencies can be an object. */
    @OptIn(SymbolInternals::class)
    fun factoryKind(
      session: FirSession,
      typeResolver: CompatTypeResolver?,
      isIde: Boolean = session.isIde(),
    ): ClassKind =
      when {
        classSymbol.typeParameterSymbols.isNotEmpty() -> ClassKind.CLASS
        hasDependencies -> ClassKind.CLASS
        classSymbol.fir.metroGeneratedInjectClassData?.hasConstructorParams == true ->
          ClassKind.CLASS
        // FIR can ask for the factory before it resolves the parent.
        parentClassHasMemberInjections(session, typeResolver, isIde) -> ClassKind.CLASS
        else -> ClassKind.OBJECT
      }

    @OptIn(SymbolInternals::class)
    private fun parentClassHasMemberInjections(
      session: FirSession,
      typeResolver: CompatTypeResolver?,
      isIde: Boolean,
    ): Boolean {
      val resolver =
        MetroFirTypeResolver.Factory(session).forOwner(classSymbol, typeResolver) ?: return false

      return classSymbol.fir.superTypeRefs.any { supertype ->
        val resolved =
          if (supertype is FirResolvedTypeRef) {
            supertype.coneType
          } else if (!isIde) {
            resolver.resolveType(supertype)
          } else {
            try {
              resolver.resolveType(supertype)
            } catch (failure: Exception) {
              if (failure is CancellationException || failure is ProcessCanceledException) {
                throw failure
              }

              // Shallow resolution during IDE indexing can miss generic types.
              return@any false
            }
          }

        val clazz = resolved.toRegularClassSymbol(session) ?: return@any false
        // The registered predicate makes this marker available during supertype resolution.
        clazz.classKind == ClassKind.CLASS &&
          clazz.resolvedCompilerAnnotationsWithClassIds.any { annotation ->
            annotation.toAnnotationClassIdSafe(session) == MetroIds.ClassIds.HasMemberInjections
          }
      }
    }

    /** Ancestors are injected before the members declared by the child. */
    fun memberParameters(session: FirSession): List<MetroFirValueParameter> {
      val inherited = memberInjections(session, includeSelf = false)
      return buildList {
        inherited.values.forEach { addAll(it) }
        declaredInjectedMembers.values.forEach { addAll(it) }
      }
    }

    private fun memberInjections(
      session: FirSession,
      includeSelf: Boolean,
    ): Map<Name, List<MetroFirValueParameter>> {
      // Wrappers have no injected members. Their context types may still be unresolved here.
      if (classSymbol.hasOrigin(session, Keys.TopLevelInjectFunctionClass)) {
        return emptyMap()
      }

      // Name allocation is local to this traversal. Declared members already claimed their names.
      val parameterNameAllocator = NameAllocator()
      constructorParameters.forEach { parameterNameAllocator.reserveName(it.name.asString()) }

      if (!includeSelf) {
        for (params in declaredInjectedMembers.values) {
          params.forEach { parameterNameAllocator.reserveName(it.name.asString()) }
        }
      }

      val helperNames =
        MemberInjectorNames(session.metroFirBuiltIns.options, session.moduleData.platform.isJvm())
      val members = LinkedHashMap<Name, List<MetroFirValueParameter>>()
      classSymbol
        .callableDeclarations(
          session,
          includeSelf = includeSelf,
          includeAncestors = !includeSelf,
        )
        .filter { callable ->
          if (callable is FirPropertySymbol) {
            if (!(callable.isVar || callable.isLateInit(session))) {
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
              members[helperNames.allocate(propertyName, 1)] = listOf(param)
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
              members[helperNames.allocate(injectedMember.name, params.size)] = params
            }
            // Handle injected fields from java supertypes (i.e. Dagger-processed)
            is FirFieldSymbol -> {
              val isJava = injectedMember.hasOrigin(session, FirDeclarationOrigin.Java.Library)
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
              members[helperNames.allocate(propertyName, 1)] = listOf(param)
            }
          }
        }
      return members
    }
  }

  @OptIn(SymbolInternals::class)
  override fun getNestedClassifiersNames(
    classSymbol: FirClassSymbol<*>,
    context: NestedClassGenerationContext,
  ): Set<Name> {
    return if (
      classSymbol.hasOrigin(
        session,
        Keys.InjectConstructorFactoryCompanionDeclaration,
        Keys.MembersInjectorCompanionDeclaration,
      )
    ) {
      // It's a factory's companion object
      emptySet()
    } else if (
      classSymbol.hasOrigin(
        session,
        Keys.InjectConstructorFactoryClassDeclaration,
        Keys.MembersInjectorClassDeclaration,
      )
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
      // Checkers run later, so rule out other class kinds before inspecting constructors.
      if (classSymbol.classKind != ClassKind.CLASS) {
        return emptySet()
      }

      val isInjectedFunction = classSymbol.hasOrigin(session, Keys.TopLevelInjectFunctionClass)
      val generateHiddenNestedClassesInFir =
        !session.metroFirBuiltIns.options.generateClassesInIr || isInjectedFunction
      if (!generateHiddenNestedClassesInFir) {
        return emptySet()
      }

      val injectedClass =
        if (isInjectedFunction) {
          val function = functionFor(classSymbol.classId)
          val params =
            function.contextParameterSymbols
              .plus(function.valueParameterSymbols)
              .filterNot { it.isAnnotatedWithAny(session, session.classIds.assistedAnnotations) }
              .map { symbol -> MetroFirValueParameter(session, symbol) }
          InjectedClass(session, classSymbol, true, params, false)
        } else {
          // A class-level injection annotation selects the primary constructor by default.
          val injectConstructor = classSymbol.findInjectLikeConstructors(session).singleOrNull()
          val constructor = injectConstructor?.constructor
          val params =
            constructor?.valueParameterSymbols.orEmpty().map {
              MetroFirValueParameter(session, it)
            }
          val isAssistedInject =
            injectConstructor?.annotation?.toAnnotationClassIdSafe(session) in
              session.classIds.assistedInjectAnnotations || params.any { it.isAssisted }

          val localSource = session.isCli() && classSymbol.origin is FirDeclarationOrigin.Source
          if (constructor != null && localSource) {
            classSymbol.fir.injectedConstructor =
              InjectedConstructor(constructor, isAssistedInject, params)
          }

          InjectedClass(session, classSymbol, injectConstructor != null, params, isAssistedInject)
        }

      val classesToGenerate = mutableSetOf<Name>()

      // Skip factory generation when generateContributionProviders is enabled and the class
      // has binding contributions — the contribution provider generates its own provides function
      // and factory. The inject factory would be redundant and leak internal types.
      // @ExposeImplBinding opts out of this skip.
      val generateFactory =
        injectedClass.isConstructorInjected && !classSymbol.usesContributionProviderPath(session)
      if (generateFactory) {
        val classId = classSymbol.classId.createNestedClassId(MetroIds.Names.MetroFactory)
        injectedClasses.getValue(classId, injectedClass)
        classesToGenerate += classId.shortClassName
      }
      if (injectedClass.declaredInjectedMembers.isNotEmpty()) {
        val classId = classSymbol.classId.createNestedClassId(MetroIds.Names.MetroMembersInjector)
        injectedClasses.getValue(classId, injectedClass)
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
          if (owner.hasOrigin(session, Keys.InjectConstructorFactoryClassDeclaration)) {
            Keys.InjectConstructorFactoryCompanionDeclaration
          } else if (owner.hasOrigin(session, Keys.MembersInjectorClassDeclaration)) {
            Keys.MembersInjectorCompanionDeclaration
          } else {
            return null
          }
        // It's a factory's companion object, just generate the declaration
        createCompanionObject(owner, companionKey).symbol
      }
      MetroIds.Names.MetroFactory -> {
        val classId = owner.classId.createNestedClassId(name)
        val injectedClass = injectedClasses.getValueIfComputed(classId) ?: return null

        val classKind =
          injectedClass.factoryKind(
            session,
            with(session.compatContext) { context.typeResolverCompat() },
          )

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
              replaceAnnotationsSafe(session, annotations + buildAssistedMarkerAnnotation())
            }
          }
          .symbol
      }
      MetroIds.Names.MetroMembersInjector -> {
        val classId = owner.classId.createNestedClassId(name)
        val injectedClass = injectedClasses.getValueIfComputed(classId) ?: return null

        createNestedClass(owner, name.capitalizeUS(), Keys.MembersInjectorClassDeclaration) {
            copyTypeParametersFrom(injectedClass.classSymbol, session)

            superType { typeParameterRefs ->
              MetroIds.ClassIds.MembersInjector.constructClassLikeType(
                arrayOf(owner.constructType(typeParameterRefs)),
              )
            }
          }
          .apply { markAsDeprecatedHidden(session) }
          .symbol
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
    if (classSymbol.hasOrigin(session, Keys.TopLevelInjectFunctionClass)) {
      return setOf(SpecialNames.INIT, MetroIds.Names.invoke)
    }

    val isFactoryClass =
      classSymbol.hasOrigin(session, Keys.InjectConstructorFactoryClassDeclaration)
    val isObject = classSymbol.classKind == ClassKind.OBJECT
    val isFactoryCreatorClass =
      (isFactoryClass && isObject) ||
        classSymbol.hasOrigin(session, Keys.InjectConstructorFactoryCompanionDeclaration)
    val isInjectorClass = classSymbol.hasOrigin(session, Keys.MembersInjectorClassDeclaration)
    val isInjectorCreatorClass =
      classSymbol.hasOrigin(session, Keys.MembersInjectorCompanionDeclaration)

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
      names += MetroIds.Names.create
      val targetClass = classSymbol.getContainingClassSymbol()?.classId ?: return emptySet()
      val injectedClass = injectedClasses.getValueIfComputed(targetClass) ?: return emptySet()
      // Only declared members matter here
      names += injectedClass.declaredInjectedMembers.keys
    }

    return names
  }

  override fun generateConstructors(context: MemberGenerationContext): List<FirConstructorSymbol> {
    if (context.owner.hasOrigin(session, Keys.TopLevelInjectFunctionClass)) {
      val function = functionFor(context.owner.classId)
      val inputs =
        function.contextParameterSymbols.plus(function.valueParameterSymbols).filterNot {
          it.isAnnotatedWithAny(session, session.classIds.assistedAnnotations)
        }
      val nonAssistedParams = inputs.map { MetroFirValueParameter(session, it) }
      val typeParamSubstitutor = typeParameterSubstitutor(function, context.owner)
      val defaultUsesSuspendProvider = function.isSuspend(session)
      return createConstructor(
          context.owner,
          Keys.Default,
          isPrimary = true,
          generateDelegatedNoArgConstructorCall = true,
        ) {
          visibility = function.visibility(session)

          val names = FunctionInputNames(inputs)

          for (param in nonAssistedParams) {
            val hasDefault = param.contextKey.hasDefault
            valueParameter(
              names.allocate(param),
              typeProvider = {
                val type = param.factoryProviderType(session, defaultUsesSuspendProvider)
                val provider = typeParamSubstitutor.substituteOrSelf(type)
                // A missing provider selects the default even when a bound value can be null.
                if (hasDefault) {
                  provider.withNullability(nullable = true, session.typeContext)
                } else {
                  provider
                }
              },
              key = Keys.RegularParameter,
              hasDefaultValue = hasDefault,
            )
          }
        }
        .apply {
          // Keep calls like Message() bound to the original function.
          markAsDeprecatedHidden(session)

          for ((i = index, param = value) in valueParameters.withIndex()) {
            val metroParam = nonAssistedParams[i]
            if (param.defaultValue != null) {
              param.replaceDefaultValue(buildSafeDefaultValueStub(session))
            }

            param.replaceAnnotationsSafe(
              session,
              buildList {
                addAll(param.annotations)
                metroParam.contextKey.typeKey.qualifier?.let { add(it.fir) }
                addAll(
                  metroParam.symbol.annotationsIn(
                    session,
                    session.classIds.optionalBindingAnnotations,
                  ),
                )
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
      } else if (context.owner.hasOrigin(session, Keys.MembersInjectorClassDeclaration)) {
        val injectedClass =
          injectedClasses.getValueIfComputed(context.owner.classId) ?: return emptyList()

        buildFactoryConstructor(context, null, null, memberParameters.getValue(injectedClass, null))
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

    if (nonNullContext.owner.hasOrigin(session, Keys.TopLevelInjectFunctionClass)) {
      check(callableId.callableName == MetroIds.Names.invoke)
      val function = functionFor(context.owner.classId)
      val typeParamSubstitutor = typeParameterSubstitutor(function, nonNullContext.owner)
      return with(session.compatContext) {
          createMemberFunction(
            nonNullContext.owner,
            Keys.TopLevelInjectFunctionClassFunction,
            callableId.callableName,
            returnTypeProvider = {
              typeParamSubstitutor.substituteOrSelf(function.resolvedReturnType)
            },
          ) {
            setFunctionFlagsCompat(operator = true, suspend = function.isSuspend(session))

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
          }
        }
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
              session.compatContext
                .buildValueParameterCopyCompat(original.fir) {
                  name = original.name
                  origin = Keys.RegularParameter.origin
                  symbol = FirValueParameterSymbol()
                  containingDeclarationSymbol = this@apply.symbol
                  // Force a resolved type ref. The source context param can still be at
                  // ANNOTATION_ARGUMENTS under LL FIR, in which case its returnTypeRef would be a
                  // FirUserTypeRef and break later argument resolution.
                  returnTypeRef = original.resolvedReturnTypeRef
                }
                .apply { replaceAnnotationsSafe(session, original.annotations) }
          }
          replaceContextParameters(contextParams)
          if (function.hasAnnotation(MetroIds.ClassIds.Composable, session)) {
            replaceAnnotationsSafe(
              session,
              listOf(buildComposableAnnotation(), buildNonRestartableAnnotation()),
            )
          }
        }
        .let { (it.symbol as FirNamedFunctionSymbol).let(::listOf) }
    }

    val targetClass =
      if (nonNullContext.owner.isCompanion(session)) {
        nonNullContext.owner.getContainingClassSymbol() ?: return emptyList()
      } else {
        nonNullContext.owner
      }
    val targetClassId = targetClass.classId

    val functions = mutableListOf<FirNamedFunctionSymbol>()
    if (targetClass.hasOrigin(session, Keys.MembersInjectorClassDeclaration)) {
      val injectedClass = injectedClasses.getValueIfComputed(targetClassId) ?: return emptyList()

      functions +=
        when (callableId.callableName) {
          MetroIds.Names.create -> {
            buildFactoryCreateFunction(
              nonNullContext,
              {
                val targetClassType =
                  injectedClass.classSymbol.constructType(
                    it.mapToArray(FirTypeParameterRef::toConeType),
                  )
                MetroIds.ClassIds.MembersInjector.constructClassLikeType(arrayOf(targetClassType))
              },
              null,
              null,
              memberParameters.getValue(injectedClass, null),
            )
          }
          else -> {
            val parameters =
              injectedClass.declaredInjectedMembers[callableId.callableName] ?: return emptyList()

            // It's a member injector name
            with(session.compatContext) {
                createMemberFunction(
                  owner = nonNullContext.owner,
                  key = Keys.MembersInjectorStaticInjectFunction,
                  name = callableId.callableName,
                  returnType = session.builtinTypes.unitType.coneType,
                ) {
                  // Add any type args if necessary
                  copyTypeParametersFrom(injectedClass.classSymbol, session)

                  // Add instance param
                  valueParameter(
                    MetroIds.Names.instance,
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
                }
              }
              .apply {
                // Mark the instance parameter as assisted since this is always provided at runtime
                valueParameters[0].apply {
                  replaceAnnotationsSafe(session, annotations + buildAssistedAnnotation())
                }
                val staticAnnotations = buildStaticAnnotations(session)
                if (staticAnnotations.isNotEmpty()) {
                  replaceAnnotationsSafe(session, annotations + staticAnnotations)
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
    functionsByClassId.getValueIfComputed(classId)
      ?: reportCompilerBug("No injected function for $classId")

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
