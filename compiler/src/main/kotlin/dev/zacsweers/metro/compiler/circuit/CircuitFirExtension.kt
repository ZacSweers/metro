// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.circuit

import dev.zacsweers.metro.compiler.MetroIds
import dev.zacsweers.metro.compiler.MetroOptions
import dev.zacsweers.metro.compiler.api.fir.GeneratedInjectClassData
import dev.zacsweers.metro.compiler.api.fir.MetroContributionHintExtension
import dev.zacsweers.metro.compiler.api.fir.MetroContributionHintExtension.ContributionHint
import dev.zacsweers.metro.compiler.api.fir.MetroFirDeclarationGenerationExtension
import dev.zacsweers.metro.compiler.api.fir.MetroOriginData
import dev.zacsweers.metro.compiler.api.fir.metroGeneratedInjectClassData
import dev.zacsweers.metro.compiler.api.fir.metroOriginData
import dev.zacsweers.metro.compiler.compat.CompatContext
import dev.zacsweers.metro.compiler.compat.CompatTypeResolver
import dev.zacsweers.metro.compiler.fir.MetroFirTypeResolver
import dev.zacsweers.metro.compiler.fir.annotationsIn
import dev.zacsweers.metro.compiler.fir.argumentAsOrNull
import dev.zacsweers.metro.compiler.fir.classIds
import dev.zacsweers.metro.compiler.fir.cliCached
import dev.zacsweers.metro.compiler.fir.compatContext
import dev.zacsweers.metro.compiler.fir.findInjectConstructorsImpl
import dev.zacsweers.metro.compiler.fir.firValues
import dev.zacsweers.metro.compiler.fir.forOwner
import dev.zacsweers.metro.compiler.fir.getOrCompute
import dev.zacsweers.metro.compiler.fir.isAnnotatedWithAny
import dev.zacsweers.metro.compiler.fir.markAsDeprecatedHidden
import dev.zacsweers.metro.compiler.fir.metroFirBuiltIns
import dev.zacsweers.metro.compiler.fir.metroFirCaches
import dev.zacsweers.metro.compiler.fir.predicates
import dev.zacsweers.metro.compiler.fir.qualifierAnnotation
import dev.zacsweers.metro.compiler.fir.rawStatusCompat
import dev.zacsweers.metro.compiler.fir.replaceAnnotationsSafe
import dev.zacsweers.metro.compiler.fir.resolveClassId
import org.jetbrains.kotlin.descriptors.ClassKind
import org.jetbrains.kotlin.descriptors.Visibilities
import org.jetbrains.kotlin.fir.FirSession
import org.jetbrains.kotlin.fir.backend.FirMetadataSource
import org.jetbrains.kotlin.fir.declarations.FirClass
import org.jetbrains.kotlin.fir.declarations.FirDeclarationDataKey
import org.jetbrains.kotlin.fir.declarations.FirDeclarationDataRegistry
import org.jetbrains.kotlin.fir.declarations.FirDeclarationOrigin
import org.jetbrains.kotlin.fir.declarations.FirFunction
import org.jetbrains.kotlin.fir.expressions.FirAnnotation
import org.jetbrains.kotlin.fir.expressions.FirGetClassCall
import org.jetbrains.kotlin.fir.extensions.ExperimentalTopLevelDeclarationsGenerationApi
import org.jetbrains.kotlin.fir.extensions.FirDeclarationPredicateRegistrar
import org.jetbrains.kotlin.fir.extensions.MemberGenerationContext
import org.jetbrains.kotlin.fir.extensions.NestedClassGenerationContext
import org.jetbrains.kotlin.fir.extensions.predicateBasedProvider
import org.jetbrains.kotlin.fir.plugin.createConstructor
import org.jetbrains.kotlin.fir.plugin.createNestedClass
import org.jetbrains.kotlin.fir.plugin.createTopLevelClass
import org.jetbrains.kotlin.fir.resolve.defaultType
import org.jetbrains.kotlin.fir.resolve.getContainingClassSymbol
import org.jetbrains.kotlin.fir.symbols.FirBasedSymbol
import org.jetbrains.kotlin.fir.symbols.SymbolInternals
import org.jetbrains.kotlin.fir.symbols.impl.FirClassLikeSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirClassSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirConstructorSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirFunctionSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirNamedFunctionSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirRegularClassSymbol
import org.jetbrains.kotlin.fir.types.ConeStarProjection
import org.jetbrains.kotlin.fir.types.FirImplicitTypeRef
import org.jetbrains.kotlin.fir.types.classId
import org.jetbrains.kotlin.fir.types.constructClassLikeType
import org.jetbrains.kotlin.fir.types.isUnit
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.declarations.IrConstructor
import org.jetbrains.kotlin.name.ClassId
import org.jetbrains.kotlin.name.Name
import org.jetbrains.kotlin.name.SpecialNames

/** Whether Circuit factory declarations must be visible in FIR. */
internal val MetroOptions.generateCircuitFactoriesInFir: Boolean
  get() = !generateClassesInIr || (generateContributionHints && generateContributionHintsInFir)

/**
 * FIR extension that generates Circuit factories.
 *
 * `@CircuitInject` functions produce a top-level factory class, while annotated classes produce a
 * nested `Factory` class.
 *
 * With IR class generation, these declarations are FIR-visible shells for contribution hints and
 * [CircuitIrExtension] fills their implementation.
 *
 * Generated factories are annotated with:
 * - `@Inject` (for Metro to generate the factory's own factory)
 * - `@ContributesIntoSet(scope)` (for Metro to contribute it to the graph)
 * - `@Origin(originClass)` (for Metro to track the origin)
 */
@OptIn(ExperimentalTopLevelDeclarationsGenerationApi::class)
public class CircuitFirExtension(session: FirSession, private val compatContext: CompatContext) :
  MetroFirDeclarationGenerationExtension(session), MetroContributionHintExtension {

  private val symbols by lazy { session.circuitFirSymbols }
  private val wrapperTypes by lazy { session.classIds.circuitWrapperTypes }

  // Caches for discovered Circuit-family annotated elements.
  private val annotatedSymbols by session.cliCached {
    findCircuitInjectSymbols(session)
  }

  private val annotatedClasses: Set<AnnotatedCircuitClass> by session.cliCached {
    annotatedSymbols
      .filterIsInstance<FirRegularClassSymbol>()
      // Only read actual declarations to avoid duplicate, plus that's what IR sees
      .filterNot { it.rawStatusCompat(session).isExpect }
      .flatMapTo(mutableSetOf()) { symbol ->
        CircuitCodegenTarget.entries.mapNotNull { target ->
          val annotation =
            symbol.annotationsIn(session, setOf(target.injectAnnotation)).firstOrNull()
          if (annotation == null) null else AnnotatedCircuitClass(symbol, target)
        }
      }
  }

  private val annotatedFunctions: List<AnnotatedCircuitFunction> by session.cliCached {
    annotatedSymbols
      .filterIsInstance<FirNamedFunctionSymbol>()
      .filter { it.callableId.classId == null } // Only top-level functions
      .filterNot { it.rawStatusCompat(session).isExpect }
      .flatMap { symbol ->
        CircuitCodegenTarget.entries.mapNotNull { target ->
          val annotation =
            symbol.annotationsIn(session, setOf(target.injectAnnotation)).firstOrNull()
          if (annotation == null) null else AnnotatedCircuitFunction(symbol, target)
        }
      }
  }

  // Map from factory ClassId -> annotated function (for top-level function factories).
  private val functionFactoriesByClassId: Map<ClassId, AnnotatedCircuitFunction> by session
    .cliCached {
      annotatedFunctions.associateBy { annotatedFunction ->
        val function = annotatedFunction.symbol
        ClassId(
          function.callableId.packageName,
          annotatedFunction.target.functionFactoryName(function.name.asString()),
        )
      }
    }

  // Hint discovery can run before the owner is resolved. Only publish a complete lookup.
  private val computedTargets = session.firValues<ClassId, CircuitFactoryTarget>()

  private val typeResolverFactory
    get() = session.metroFirCaches.typeResolverFactory

  override fun FirDeclarationPredicateRegistrar.registerPredicates() {
    register(session.predicates.circuitInjectPredicate)
    register(session.predicates.assistedAnnotationPredicate)
    register(session.predicates.assistedFactoryAnnotationPredicate)
    register(session.predicates.qualifiersPredicate)
  }

  // Top-level circuit functions
  @ExperimentalTopLevelDeclarationsGenerationApi
  override fun getTopLevelClassIds(): Set<ClassId> {
    return functionFactoriesByClassId.keys
  }

  @ExperimentalTopLevelDeclarationsGenerationApi
  override fun generateTopLevelClassLikeDeclaration(classId: ClassId): FirClassLikeSymbol<*>? {
    val factoryTarget = getOrComputeFunctionTarget(classId)
    if (factoryTarget != null) {
      return generateFactoryClass(
        factoryTarget,
        null,
        // Function targets get their factory type from the function's return type.
        checkNotNull(factoryTarget.factoryType),
        // We don't know hasConstructorParams yet, for now always generate as CLASS
        hasConstructorParams = true,
      )
    }

    return null
  }

  override fun getNestedClassifiersNames(
    classSymbol: FirClassSymbol<*>,
    context: NestedClassGenerationContext,
  ): Set<Name> {
    // Just check if annotated, defer full computation to generation
    return annotatedClasses
      .asSequence()
      .filter { it.symbol == classSymbol }
      .mapTo(mutableSetOf()) { it.target.nestedFactoryName }
  }

  override fun generateNestedClassLikeDeclaration(
    owner: FirClassSymbol<*>,
    name: Name,
    context: NestedClassGenerationContext,
  ): FirClassLikeSymbol<*>? {
    val annotatedClass =
      annotatedClasses.firstOrNull { it.symbol == owner && it.target.nestedFactoryName == name }
        ?: return null

    val resolver = with(session.compatContext) { context.typeResolverCompat() }
    val target = getOrComputeClassTarget(annotatedClass, resolver) ?: return null

    // A null type means the owner isn't a Presenter or Ui, which CircuitInjectClassChecker reports.
    // Still generate the factory, because contributions and nested class names refer to it.
    val factoryType = factoryType(owner, target, resolver)

    // Class-based factories always have constructor params (provider or assisted factory)
    return generateFactoryClass(target, owner, factoryType, hasConstructorParams = true)
  }

  /**
   * Determines whether [owner]'s nested factory is a `Presenter.Factory` or a `Ui.Factory`. This
   * does a BFS through [owner]'s supertypes for the [target]'s Presenter or Ui class. It returns
   * null if it finds neither.
   *
   * Nested classes can be requested before Kotlin resolves [owner]'s supertypes, so this reads them
   * through `FirSupertypeLookup`. Top-level function factories skip this search. Their factory type
   * comes from the function's return type.
   */
  private fun factoryType(
    owner: FirClassSymbol<*>,
    target: CircuitFactoryTarget,
    resolver: CompatTypeResolver?,
  ): FactoryType? {
    val supertypeLookup = session.metroFirBuiltIns.supertypeLookup
    val queue = ArrayDeque<FirClassSymbol<*>>()
    val seen = mutableSetOf<ClassId>()
    queue.add(owner)

    // The owner may be an @AssistedFactory nested inside the actual Presenter/Ui class, so search
    // its containing class too.
    if (target.instantiationType == InstantiationType.ASSISTED_FACTORY) {
      val parent = owner.getContainingClassSymbol() as? FirClassSymbol<*>
      if (parent != null) {
        queue.add(parent)
      }
    }

    while (queue.isNotEmpty()) {
      val current = queue.removeFirst()
      if (!seen.add(current.classId)) {
        continue
      }

      // Kotlin's resolver works in the owner's scope, so only use it for the owner's supertypes.
      val localResolver = resolver.takeIf { current == owner }
      for (parent in supertypeLookup.directSuperClasses(current, ownerResolver = localResolver)) {
        when (parent.classId) {
          target.codegenTarget.presenterClassId -> return FactoryType.PRESENTER
          target.codegenTarget.uiClassId -> return FactoryType.UI
          else -> queue.add(parent)
        }
      }
    }

    return null
  }

  override fun getCallableNamesForClass(
    classSymbol: FirClassSymbol<*>,
    context: MemberGenerationContext,
  ): Set<Name> {
    val origin = classSymbol.origin as? FirDeclarationOrigin.Plugin
    if (origin?.key !is CircuitOrigins.FactoryClass) {
      return emptySet()
    }

    // Other interface functions are materialized as fake overrides and finalized in IR.
    return setOf(SpecialNames.INIT)
  }

  @OptIn(SymbolInternals::class)
  override fun generateConstructors(context: MemberGenerationContext): List<FirConstructorSymbol> {
    val target = context.owner.fir.circuitFactoryTargetData ?: return emptyList()

    // Resolve the source parameters only after Kotlin has made their types available.
    val parameterOwner =
      when (target.instantiationType) {
        InstantiationType.FUNCTION -> target.originalFunctionSymbol
        InstantiationType.CLASS -> {
          val constructors = target.classSymbol?.circuitInjectConstructors(session)
          constructors?.singleOrNull()?.constructor
        }

        InstantiationType.ASSISTED_FACTORY -> null
      }
    val parameters = parameterOwner?.valueParameterSymbols.orEmpty()
    val sources = ArrayList<CircuitParameterSource>(parameters.size)

    val constructor =
      createConstructor(
        context.owner,
        CircuitOrigins.FactoryConstructor,
        isPrimary = true,
        generateDelegatedNoArgConstructorCall = true,
      ) {
        visibility = Visibilities.Public

        if (target.instantiationType == InstantiationType.ASSISTED_FACTORY) {
          // Resolving the SAM return type and its supertypes is unsafe during member generation.
          // The generated factory only needs the nested assisted factory itself.
          valueParameter(CircuitNames.factoryField, checkNotNull(target.classSymbol).defaultType())
          return@createConstructor
        }

        val factoryType = target.factoryType ?: return@createConstructor

        for (param in parameters) {
          val type = param.resolvedReturnTypeRef.coneType
          val classId = type.classId
          val source =
            target.codegenTarget.parameterSource(
              factoryType,
              target.instantiationType,
              classId,
              wrapperTypes,
              hasStarArgument = ConeStarProjection in type.typeArguments,
            ) { supertype ->
              classId != null && symbols?.isOrImplements(classId, supertype) == true
            }

          // Keep runtime arguments in source order even though the factory stores only
          // dependencies.
          sources.add(source)
          val parameterType =
            source.factoryParameterType(type) {
              MetroIds.ClassIds.metroProvider.constructClassLikeType(arrayOf(it))
            } ?: continue

          valueParameter(param.name, parameterType)
        }
      }

    constructor.circuitParameterSources = sources

    // Copy qualifiers from the same parameters that supplied the factory's types.
    val originalParamsByName = parameters.associateBy { it.name }
    for (constructorParam in constructor.valueParameters) {
      val originalParam = originalParamsByName[constructorParam.name] ?: continue
      val qualifier = originalParam.qualifierAnnotation(session) ?: continue
      constructorParam.replaceAnnotationsSafe(
        session,
        constructorParam.annotations + qualifier.fir,
      )
    }

    return listOf(constructor.symbol)
  }

  // Indicate where our generated contributing classes are. These are all the `@IntoSet` annotated
  // factories
  override fun getContributionHints(): List<ContributionHint> {
    val classHints = annotatedClasses.mapNotNull { annotatedClass ->
      val target = getOrComputeClassTarget(annotatedClass) ?: return@mapNotNull null
      ContributionHint(contributingClassId = target.factoryClassId, scope = target.scopeClassId)
    }
    val functionHints =
      functionFactoriesByClassId.keys.mapNotNull { factoryClassId ->
        val target = getOrComputeFunctionTarget(factoryClassId) ?: return@mapNotNull null
        ContributionHint(contributingClassId = target.factoryClassId, scope = target.scopeClassId)
      }
    return classHints + functionHints
  }

  private fun generateFactoryClass(
    target: CircuitFactoryTarget,
    owner: FirClassSymbol<*>?,
    // Null for a class target that's neither a Presenter nor a Ui. Its factory gets no supertype.
    factoryType: FactoryType?,
    // TODO not currently able to fully implement this
    hasConstructorParams: Boolean,
  ): FirClassLikeSymbol<*> {
    val classKind = if (hasConstructorParams) ClassKind.CLASS else ClassKind.OBJECT

    val key = CircuitOrigins.FactoryClass(target.codegenTarget, factoryType)
    val supertype = factoryType?.let {
      target.codegenTarget.factoryClassId(it).constructClassLikeType()
    }
    val factoryClass =
      if (owner != null) {
        createNestedClass(
          owner,
          target.codegenTarget.nestedFactoryName,
          key,
          classKind = classKind,
        ) {
          if (supertype != null) {
            superType(supertype)
          }
        }
      } else {
        createTopLevelClass(target.factoryClassId, key, classKind = classKind) {
          if (supertype != null) {
            superType(supertype)
          }
        }
      }

    factoryClass.metroGeneratedInjectClassData =
      GeneratedInjectClassData(hasConstructorParams = hasConstructorParams)

    factoryClass.circuitFactoryTargetData = target.copy(factoryType = factoryType)
    target.originClassId?.let { originClassId ->
      factoryClass.metroOriginData = MetroOriginData(originClassId)
    }

    // Add annotations
    val annotations = buildList {
      // @Inject
      add(session.buildCircuitInjectAnnotation())

      // @ContributesIntoSet(scope)
      add(session.buildCircuitContributesIntoSetAnnotation(target.scopeClassId))

      // Propagate any qualifier annotation from the source declaration.
      val qualifierSource: FirBasedSymbol<*>? = target.classSymbol ?: target.originalFunctionSymbol
      qualifierSource?.qualifierAnnotation(session)?.fir?.let(::add)
    }

    factoryClass.replaceAnnotationsSafe(session, annotations)

    factoryClass.markAsDeprecatedHidden(session)

    return factoryClass.symbol
  }

  private fun computeFactoryTarget(
    function: FirFunctionSymbol<*>,
    factoryClassId: ClassId,
    typeResolver: MetroFirTypeResolver,
    codegenTarget: CircuitCodegenTarget,
    factoryType: FactoryType,
  ): CircuitFactoryTarget? {
    val annotation =
      function.annotationsIn(session, setOf(codegenTarget.injectAnnotation)).firstOrNull()
        ?: return null

    val (screenType, scopeType) = extractCircuitInjectArgs(annotation, typeResolver) ?: return null

    return CircuitFactoryTarget(
      originClassId = null, // For functions, there is no origin to point at statically
      codegenTarget = codegenTarget,
      factoryClassId = factoryClassId,
      screenType = screenType,
      scopeClassId = scopeType,
      classSymbol = null,
      instantiationType = InstantiationType.FUNCTION,
      originalFunctionSymbol = function,
      factoryType = factoryType,
    )
  }

  /**
   * Contribution hints need the screen and scope before the factory class exists. Read the class
   * annotations here and defer the source parameters until [generateConstructors].
   */
  private fun computeFactoryTarget(
    classSymbol: FirClassSymbol<*>,
    typeResolver: MetroFirTypeResolver,
    codegenTarget: CircuitCodegenTarget,
  ): CircuitFactoryTarget? {
    val annotation =
      classSymbol.annotationsIn(session, setOf(codegenTarget.injectAnnotation)).firstOrNull()
        ?: return null

    val (screenType, scopeType) = extractCircuitInjectArgs(annotation, typeResolver) ?: return null

    val factoryClassId = classSymbol.classId.createNestedClassId(codegenTarget.nestedFactoryName)

    return CircuitFactoryTarget(
      originClassId = classSymbol.classId,
      codegenTarget = codegenTarget,
      factoryClassId = factoryClassId,
      screenType = screenType,
      scopeClassId = scopeType,
      classSymbol = classSymbol,
      instantiationType =
        InstantiationType.forClass(
          classSymbol.isAnnotatedWithAny(session, session.classIds.assistedFactoryAnnotations),
        ),
    )
  }

  private fun extractCircuitInjectArgs(
    annotation: FirAnnotation,
    typeResolver: MetroFirTypeResolver,
  ): Pair<ClassId, ClassId>? {
    // First arg is screen, second is scope
    val screenArg =
      annotation.argumentAsOrNull<FirGetClassCall>(session, CircuitNames.screen, 0) ?: return null
    val scopeArg =
      annotation.argumentAsOrNull<FirGetClassCall>(session, CircuitNames.scope, 1) ?: return null

    val screenType = screenArg.resolveClassId(session, typeResolver) ?: return null
    val scopeType = scopeArg.resolveClassId(session, typeResolver) ?: return null

    return screenType to scopeType
  }

  internal companion object {
    fun findCircuitInjectSymbols(session: FirSession): List<FirBasedSymbol<*>> {
      return session.predicateBasedProvider.getSymbolsByPredicate(
        session.predicates.circuitInjectPredicate,
      )
    }

    fun findCircuitInjectFunctions(
      annotatedSymbols: List<FirBasedSymbol<*>>,
      session: FirSession,
      target: CircuitCodegenTarget,
    ): List<FirNamedFunctionSymbol> {
      return annotatedSymbols
        .filterIsInstance<FirNamedFunctionSymbol>()
        .filter { it.callableId.classId == null } // Only top-level functions
        .filterNot { it.rawStatusCompat(session).isExpect }
        .filter {
          it.annotationsIn(session, setOf(target.injectAnnotation)).firstOrNull() != null
        }
    }
  }

  /** Gets or lazily computes and caches the factory target for a class-based factory. */
  private fun getOrComputeClassTarget(
    annotatedClass: AnnotatedCircuitClass,
    resolver: CompatTypeResolver? = null,
  ): CircuitFactoryTarget? {
    val classSymbol = annotatedClass.symbol
    val codegenTarget = annotatedClass.target
    val factoryClassId = classSymbol.classId.createNestedClassId(codegenTarget.nestedFactoryName)
    return computedTargets.getOrCompute(factoryClassId) {
      val typeResolver =
        typeResolverFactory.forOwner(classSymbol, resolver) ?: return@getOrCompute null
      computeFactoryTarget(classSymbol, typeResolver, codegenTarget)
    }
  }

  /** Gets or lazily computes and caches the factory target for a function-based factory. */
  private fun getOrComputeFunctionTarget(factoryClassId: ClassId): CircuitFactoryTarget? {
    return computedTargets.getOrCompute(factoryClassId) {
      val annotatedFunction = functionFactoriesByClassId[factoryClassId] ?: return@getOrCompute null
      val function = annotatedFunction.symbol
      val typeResolver =
        with(compatContext) { typeResolverFactory.create(function) } ?: return@getOrCompute null
      @OptIn(SymbolInternals::class) val returnTypeRef = function.fir.returnTypeRef
      val returnType =
        if (returnTypeRef is FirImplicitTypeRef) {
          // Assume it's Unit/UI. Checker will validate otherwise later
          session.builtinTypes.unitType.coneType
        } else {
          typeResolver.resolveType(returnTypeRef)
        }
      val factoryType = annotatedFunction.target.functionFactoryType(returnType.isUnit)
      computeFactoryTarget(
        function,
        factoryClassId,
        typeResolver,
        annotatedFunction.target,
        factoryType,
      )
    }
  }

  public class Factory : MetroFirDeclarationGenerationExtension.Factory {
    override fun create(
      session: FirSession,
      options: MetroOptions,
      compatContext: CompatContext,
    ): MetroFirDeclarationGenerationExtension? {
      if (!options.enableCircuitCodegen) return null
      if (!options.generateCircuitFactoriesInFir) return null
      return CircuitFirExtension(session, compatContext)
    }
  }
}

/** Use the same injectable constructor for parameter validation and factory generation. */
internal fun FirClassSymbol<*>.circuitInjectConstructors(session: FirSession) =
  findInjectConstructorsImpl(session, session.classIds.circuitInjectAnnotations, checkClass = true)

private data class AnnotatedCircuitClass(
  val symbol: FirRegularClassSymbol,
  val target: CircuitCodegenTarget,
)

private data class AnnotatedCircuitFunction(
  val symbol: FirFunctionSymbol<*>,
  val target: CircuitCodegenTarget,
)

/**
 * Holds all information needed to generate a Circuit factory.
 *
 * Contribution hints can use the screen and scope as soon as the annotation resolves. Each
 * generated class gets its own copy with the factory type. Constructor generation resolves the
 * remaining parameters without changing the metadata attached to the class.
 */
internal data class CircuitFactoryTarget(
  /** The original class that the factory is for (used for @Origin annotation). */
  val originClassId: ClassId?,
  /** The Circuit runtime family this factory targets. */
  val codegenTarget: CircuitCodegenTarget,
  /** The ClassId of the factory to generate. */
  val factoryClassId: ClassId,
  /** The screen type from @CircuitInject. */
  val screenType: ClassId,
  /** The scope ClassId from @CircuitInject. */
  val scopeClassId: ClassId,
  /** Stored for deferred population. Null for function targets. */
  internal val classSymbol: FirClassSymbol<*>?,
  val instantiationType: InstantiationType,
  /** The original function symbol. Only set for function-based factories. */
  val originalFunctionSymbol: FirFunctionSymbol<*>? = null,
  /** A class target can supply hints before FIR knows whether it implements Presenter or Ui. */
  val factoryType: FactoryType? = null,
) {
  object Attribute : FirDeclarationDataKey()
}

internal var FirClass.circuitFactoryTargetData: CircuitFactoryTarget? by
  FirDeclarationDataRegistry.data(CircuitFactoryTarget.Attribute)

internal val IrClass.circuitFactoryTargetData: CircuitFactoryTarget?
  get() = (metadata as? FirMetadataSource.Class)?.fir?.circuitFactoryTargetData

private object CircuitParameterSourcesKey : FirDeclarationDataKey()

private var FirFunction.circuitParameterSources: List<CircuitParameterSource>? by
  FirDeclarationDataRegistry.data(CircuitParameterSourcesKey)

internal val IrConstructor.circuitParameterSources: List<CircuitParameterSource>?
  get() = (metadata as? FirMetadataSource.Function)?.fir?.circuitParameterSources
