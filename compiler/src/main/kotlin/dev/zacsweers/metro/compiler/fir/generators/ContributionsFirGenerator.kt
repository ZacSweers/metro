// Copyright (C) 2025 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.fir.generators

import dev.zacsweers.metro.compiler.MetroIds
import dev.zacsweers.metro.compiler.api.fir.MetroContributions
import dev.zacsweers.metro.compiler.api.fir.MetroFirDeclarationGenerationExtension
import dev.zacsweers.metro.compiler.api.fir.MetroFirDeclarationGenerationExtension.ContributionTarget
import dev.zacsweers.metro.compiler.asName
import dev.zacsweers.metro.compiler.compat.CompatContext
import dev.zacsweers.metro.compiler.compat.CompatTypeResolver
import dev.zacsweers.metro.compiler.contributionProviderFunctionName
import dev.zacsweers.metro.compiler.contributionSimpleName
import dev.zacsweers.metro.compiler.expectAsOrNull
import dev.zacsweers.metro.compiler.fir.FirRefTypeKey
import dev.zacsweers.metro.compiler.fir.FunctionInputNames
import dev.zacsweers.metro.compiler.fir.Keys
import dev.zacsweers.metro.compiler.fir.MetroFirAnnotation
import dev.zacsweers.metro.compiler.fir.MetroFirTypeResolver
import dev.zacsweers.metro.compiler.fir.MetroFirValueParameter
import dev.zacsweers.metro.compiler.fir.annotationsIn
import dev.zacsweers.metro.compiler.fir.bindingArgument
import dev.zacsweers.metro.compiler.fir.buildClassReference
import dev.zacsweers.metro.compiler.fir.buildFullSubstitutionMap
import dev.zacsweers.metro.compiler.fir.buildHiddenFromObjCAnnotation
import dev.zacsweers.metro.compiler.fir.buildSafeDefaultValueStub
import dev.zacsweers.metro.compiler.fir.buildSimpleAnnotation
import dev.zacsweers.metro.compiler.fir.buildSimpleValueParameter
import dev.zacsweers.metro.compiler.fir.classIds
import dev.zacsweers.metro.compiler.fir.cliCached
import dev.zacsweers.metro.compiler.fir.compatContext
import dev.zacsweers.metro.compiler.fir.copyParameters
import dev.zacsweers.metro.compiler.fir.findInjectLikeConstructors
import dev.zacsweers.metro.compiler.fir.firValues
import dev.zacsweers.metro.compiler.fir.forOwner
import dev.zacsweers.metro.compiler.fir.generateMemberFunction
import dev.zacsweers.metro.compiler.fir.getOrCompute
import dev.zacsweers.metro.compiler.fir.hasImplicitClassKey
import dev.zacsweers.metro.compiler.fir.hasMetroDefault
import dev.zacsweers.metro.compiler.fir.hasOrigin
import dev.zacsweers.metro.compiler.fir.ignoresQualifier
import dev.zacsweers.metro.compiler.fir.injectedFunctionSource
import dev.zacsweers.metro.compiler.fir.isAnnotatedWithAny
import dev.zacsweers.metro.compiler.fir.isBindingContainer
import dev.zacsweers.metro.compiler.fir.isKiaIntoMultibinding
import dev.zacsweers.metro.compiler.fir.isResolved
import dev.zacsweers.metro.compiler.fir.isSuspend
import dev.zacsweers.metro.compiler.fir.mapKeyAnnotation
import dev.zacsweers.metro.compiler.fir.mapKeyClassValueExpression
import dev.zacsweers.metro.compiler.fir.markAsDeprecatedHidden
import dev.zacsweers.metro.compiler.fir.metroFirBuiltIns
import dev.zacsweers.metro.compiler.fir.metroFirCaches
import dev.zacsweers.metro.compiler.fir.predicates
import dev.zacsweers.metro.compiler.fir.priority
import dev.zacsweers.metro.compiler.fir.qualifierAnnotation
import dev.zacsweers.metro.compiler.fir.referencedClassId
import dev.zacsweers.metro.compiler.fir.replaceAnnotationsSafe
import dev.zacsweers.metro.compiler.fir.resolveClassId
import dev.zacsweers.metro.compiler.fir.resolveDefaultBindingTypeKey
import dev.zacsweers.metro.compiler.fir.resolveInOwner
import dev.zacsweers.metro.compiler.fir.resolvedBindingArgument
import dev.zacsweers.metro.compiler.fir.resolvedScopeClassId
import dev.zacsweers.metro.compiler.fir.scopeAnnotations
import dev.zacsweers.metro.compiler.fir.scopeArgument
import dev.zacsweers.metro.compiler.fir.substitutor
import dev.zacsweers.metro.compiler.fir.usesContributionProviderPath
import dev.zacsweers.metro.compiler.graph.identity.typeIdentity
import dev.zacsweers.metro.compiler.mapNotNullToSet
import dev.zacsweers.metro.compiler.mapToSet
import dev.zacsweers.metro.compiler.reportCompilerBug
import dev.zacsweers.metro.compiler.withImplicitClassKey
import org.jetbrains.kotlin.builtins.StandardNames
import org.jetbrains.kotlin.descriptors.ClassKind
import org.jetbrains.kotlin.descriptors.Modality
import org.jetbrains.kotlin.fir.FirSession
import org.jetbrains.kotlin.fir.backend.native.interop.parentsWithSelf
import org.jetbrains.kotlin.fir.caches.FirCache
import org.jetbrains.kotlin.fir.caches.firCachesFactory
import org.jetbrains.kotlin.fir.declarations.FirFunction
import org.jetbrains.kotlin.fir.declarations.builder.buildTypeParameterCopy
import org.jetbrains.kotlin.fir.declarations.primaryConstructorIfAny
import org.jetbrains.kotlin.fir.declarations.toAnnotationClass
import org.jetbrains.kotlin.fir.declarations.toAnnotationClassIdSafe
import org.jetbrains.kotlin.fir.expressions.FirAnnotation
import org.jetbrains.kotlin.fir.expressions.FirAnnotationCall
import org.jetbrains.kotlin.fir.expressions.FirGetClassCall
import org.jetbrains.kotlin.fir.expressions.builder.buildAnnotationArgumentMapping
import org.jetbrains.kotlin.fir.expressions.builder.buildAnnotationCallCopy
import org.jetbrains.kotlin.fir.expressions.builder.buildAnnotationCopy
import org.jetbrains.kotlin.fir.expressions.builder.buildLiteralExpression
import org.jetbrains.kotlin.fir.expressions.toReference
import org.jetbrains.kotlin.fir.extensions.ExperimentalTopLevelDeclarationsGenerationApi
import org.jetbrains.kotlin.fir.extensions.FirDeclarationGenerationExtension
import org.jetbrains.kotlin.fir.extensions.FirDeclarationPredicateRegistrar
import org.jetbrains.kotlin.fir.extensions.MemberGenerationContext
import org.jetbrains.kotlin.fir.extensions.NestedClassGenerationContext
import org.jetbrains.kotlin.fir.extensions.predicateBasedProvider
import org.jetbrains.kotlin.fir.plugin.createDefaultPrivateConstructor
import org.jetbrains.kotlin.fir.plugin.createNestedClass
import org.jetbrains.kotlin.fir.plugin.createTopLevelClass
import org.jetbrains.kotlin.fir.references.impl.FirSimpleNamedReference
import org.jetbrains.kotlin.fir.render
import org.jetbrains.kotlin.fir.resolve.defaultType
import org.jetbrains.kotlin.fir.resolve.providers.symbolProvider
import org.jetbrains.kotlin.fir.resolve.substitution.substitutorByMap
import org.jetbrains.kotlin.fir.resolve.toRegularClassSymbol
import org.jetbrains.kotlin.fir.scopes.impl.toConeType
import org.jetbrains.kotlin.fir.symbols.SymbolInternals
import org.jetbrains.kotlin.fir.symbols.impl.FirClassLikeSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirClassSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirConstructorSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirNamedFunctionSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirRegularClassSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirTypeParameterSymbol
import org.jetbrains.kotlin.fir.toFirResolvedTypeRef
import org.jetbrains.kotlin.fir.types.ConeKotlinType
import org.jetbrains.kotlin.fir.types.FirResolvedTypeRef
import org.jetbrains.kotlin.fir.types.FirTypeRef
import org.jetbrains.kotlin.fir.types.coneType
import org.jetbrains.kotlin.fir.types.coneTypeOrNull
import org.jetbrains.kotlin.fir.types.isMarkedNullable
import org.jetbrains.kotlin.name.CallableId
import org.jetbrains.kotlin.name.ClassId
import org.jetbrains.kotlin.name.Name
import org.jetbrains.kotlin.name.SpecialNames
import org.jetbrains.kotlin.name.StandardClassIds
import org.jetbrains.kotlin.types.ConstantValueKind
import org.jetbrains.kotlin.types.Variance

/** A generated wrapper has no imports. Resolve the contribution in the function's file. */
internal fun FirClassSymbol<*>.contributionResolver(session: FirSession): MetroFirTypeResolver? {
  val factory = session.metroFirCaches.typeResolverFactory
  val source = injectedFunctionSource ?: return factory.create(this)
  return with(session.compatContext) { factory.create(source) }
}

// TODO a bunch of this could probably be cleaned up now that the functions are generated in IR
/**
 * Generates `@MetroContribution`-annotated nested contribution classes for
 * `@Contributes*`-annotated classes (and any external interop extensions that report
 * [ContributionTarget][dev.zacsweers.metro.compiler.api.fir.MetroFirDeclarationGenerationExtension.ContributionTarget]s).
 */
internal class ContributionsFirGenerator(
  session: FirSession,
  private val useDirectBindingDeclarations: Boolean,
  private val externalExtensions: List<MetroFirDeclarationGenerationExtension>,
) : FirDeclarationGenerationExtension(session) {

  companion object {
    /** Suffix appended to the contributing class name for the holder class. */
    /** Prefix for synthetic scoped provider qualifier names. */
    private const val SCOPED_PROVIDER_PREFIX = "metro_scoped_"
  }

  private val generateContributionProviders: Boolean
    get() = session.metroFirBuiltIns.options.generateContributionProviders

  private val maxGeneratedClassNameLength: Int
    get() = session.metroFirBuiltIns.options.maxGeneratedClassNameLength

  /** Selects the bindings for one container in declaration order. */
  private fun ContributionsHolder.bindingContributions(
    scopeClassId: ClassId,
  ): List<Contribution.BindingContribution> {
    val contributions = findContributions(contributingClassSymbol) ?: return emptyList()
    val resolver = contributingClassSymbol.contributionResolver(session)
    return contributions.filterIsInstance<Contribution.BindingContribution>().filter {
      it.annotation.resolvedScopeClassId(session, resolver) == scopeClassId
    }
  }

  /** Whether a contributing class is scoped (has a scope annotation like @SingleIn). */
  private fun FirClassSymbol<*>.isScoped(): Boolean =
    resolvedCompilerAnnotationsWithClassIds.scopeAnnotations(session).any()

  /** Synthetic qualifier name for scoped instance sharing. */
  private fun syntheticScopedQualifierName(contributingClassId: ClassId): String =
    "$SCOPED_PROVIDER_PREFIX${contributingClassId.asString()}"

  /** Synthetic function name for scoped instance provider. */
  private fun syntheticScopedFunctionName(
    contributingClassSymbol: FirClassSymbol<*>,
    containerClassId: ClassId,
    scopeClassId: ClassId,
  ): Name =
    contributionProviderFunctionName(
      parentClassId = containerClassId,
      legacyName =
        "provideScopedInstance${contributingClassSymbol.classId.contributionSimpleName()}",
      contributingClassId = contributingClassSymbol.classId,
      scopeClassId = scopeClassId,
      kind = "scoped",
      boundClassId = null,
      nullable = false,
      boundType = { null },
      qualifier = null,
      mapKey = null,
      maxBytes = maxGeneratedClassNameLength,
    )

  /** Bindings for a scoped class share an instance within the same container. */
  private fun List<Contribution.BindingContribution>.needsSyntheticScopedProvider(): Boolean =
    size > 1 && first().annotatedType.isScoped()

  private val typeResolverFactory
    get() = session.metroFirCaches.typeResolverFactory

  // A holder's name follows directly from the contributing class ID without resolving its scope.
  private val contributionHolders = session.firValues<ClassId, ContributionsHolder>()
  private val functionHolderSources = session.firValues<ClassId, ClassId>()
  private val contributionContainerScopes:
    FirCache<ClassId, Map<ClassId, ClassId>, ContributionsHolder> =
    session.firCachesFactory.createCache { _, holder -> holder.computeContainerScopes() }

  /**
   * Tracks the `BindsMirror` class ids that *this* generator is responsible for generating.
   *
   * Both this generator and [BindingMirrorClassFirGenerator] can generate a `BindsMirror` nested
   * class, but for different owners (this one handles `@MetroContribution` class declarations; the
   * other handles classes with direct `@Binds`/`@Multibinds` members), they claim `INIT` for the
   * same class and the composite emits two identical private constructors into the FIR.
   */
  private val mirrorClassesToGenerate = session.firValues<ClassId, Unit>()

  /**
   * We resolve explicit binding types in the contributing class's scope because provider functions
   * are generated in a different scope. We pass the resolved type as the cache context so failed
   * lookups leave the cache empty for that annotation and can be retried.
   */
  private val explicitBindingTypes = session.firValues<FirAnnotation, FirResolvedTypeRef>()

  /** Cache for [resolveDefaultBindingTypeKey] results to avoid redundant resolution. */
  private val defaultBindingTypeKeyCache = session.firValues<ClassId, FirRefTypeKey>()

  /** Resolving a generated wrapper during top-level name enumeration re-enters the FIR provider. */
  private fun functionHolder(classId: ClassId): ContributionsHolder? {
    val wrapperId = functionHolderSources.getValueIfComputed(classId) ?: return null
    val wrapper = session.metroFirCaches.contributingFunctionWrapper(wrapperId) ?: return null

    return contributionHolders.getOrCompute(classId) { ContributionsHolder(wrapperId, wrapper) }
  }

  /**
   * Returns the provider holder for [classId], or the function wrapper if it owns the containers.
   */
  private fun getHolder(classId: ClassId): ContributionsHolder? {
    val existing = contributionHolders.getValueIfComputed(classId)
    if (!generateContributionProviders) {
      return existing
    }

    val holder = existing ?: functionHolder(classId) ?: return null
    if (!holder.contributingClassSymbol.usesContributionProviderPath(session)) return null
    return holder
  }

  private fun ContributionsHolder.containerScopes(): Map<ClassId, ClassId> =
    contributionContainerScopes.getValue(contributingClassId, this)

  private fun ContributionsHolder.computeContainerScopes(): Map<ClassId, ClassId> {
    val resolver = contributingClassSymbol.contributionResolver(session)
    val annotations =
      contributingClassSymbol.resolvedCompilerAnnotationsWithClassIds.annotationsIn(
        session,
        session.classIds.allContributesAnnotations,
      )
    val scopes = annotations.mapNotNullToSet { it.resolvedScopeClassId(session, resolver) }
    if (generateContributionProviders) {
      return MetroContributions.containerScopes(
        contributingClassId,
        scopes,
        maxGeneratedClassNameLength,
      )
    }

    return scopes.associateBy { scope ->
      MetroContributions.metroContributionClassId(contributingClassId, scope)
    }
  }

  private fun ContributionsHolder.scopeForContainer(containerClassId: ClassId): ClassId? =
    containerScopes()[containerClassId]

  /**
   * Maps external target class IDs to their generated contribution names and scope class IDs.
   *
   * Targets are reported by [MetroFirDeclarationGenerationExtension.getContributionTargets]. Metro
   * generates the same nested `MetroContribution`-annotated interface it generates for
   * `@ContributesTo`, with the `KClass<*>` scope argument filled in during nested class generation.
   */
  private val externalScopesByClassId by session.cliCached {
    externalExtensions
      .flatMap { it.getContributionTargets() }
      .groupBy(keySelector = { it.contributingClassId }, valueTransform = { it.scope })
      .mapValues { [_, scopes] ->
        scopes.distinct().associateBy { MetroContributions.metroContributionName(it) }
      }
  }

  private fun externalScopesFor(classId: ClassId): Map<Name, ClassId> =
    externalScopesByClassId[classId].orEmpty()

  /** Keep the original scope argument when FIR can't resolve it during nested class discovery. */
  private class MarkerScope(val classId: ClassId?, val argument: FirGetClassCall)

  // For each contributing class, track its nested contribution classes and their scope arguments.
  private val contributingClassToScopedContributions:
    FirCache<FirClassSymbol<*>, Map<Name, MarkerScope>, CompatTypeResolver?> =
    session.firCachesFactory.createCache { contributingClassSymbol, ownerResolver ->
      val contributionAnnotations =
        contributingClassSymbol.resolvedCompilerAnnotationsWithClassIds
          .annotationsIn(session, session.classIds.allContributesAnnotations)
          .toList()

      val contributionNamesToScopeArgs = mutableMapOf<Name, MarkerScope>()

      if (contributionAnnotations.isNotEmpty()) {
        val typeResolver = typeResolverFactory.forOwner(contributingClassSymbol, ownerResolver)

        // We create a contribution class for each scope being contributed to. E.g. if there are
        // contributions for AppScope and LibScope we'll create `MetroContributionToLibScope` and
        // `MetroContributionToAppScope`
        // Resolve aliases for identity while preserving existing source contribution marker names.
        for (annotation in contributionAnnotations) {
          val scopeArgument = annotation.scopeArgument(session) ?: continue
          val scopeClassId = annotation.resolvedScopeClassId(session, typeResolver)
          val nestedContributionName =
            sourceContributionName(
              contributingClassSymbol.classId,
              scopeArgument,
              scopeClassId,
            )

          val existingScope = contributionNamesToScopeArgs[nestedContributionName]?.classId
          val needsFullName = existingScope != null && existingScope != scopeClassId
          val markerName =
            if (needsFullName && scopeClassId != null) {
              MetroContributions.metroContributionName(scopeClassId)
            } else {
              nestedContributionName
            }

          contributionNamesToScopeArgs[markerName] =
            MarkerScope(
              scopeClassId,
              scopeClassId?.let { buildClassReference(session, it) } ?: scopeArgument,
            )
        }
      }
      contributionNamesToScopeArgs
    }

  override fun FirDeclarationPredicateRegistrar.registerPredicates() {
    register(session.predicates.contributesAnnotationPredicate)
    register(session.predicates.functionContributionPredicate)
    register(session.predicates.contributesBindingLikeAnnotationsPredicate)
    register(session.predicates.bindingContainerPredicate)
    register(session.predicates.mapKeysPredicate)
    register(session.predicates.qualifiersPredicate)
    register(session.predicates.assistedFactoryAnnotationPredicate)
  }

  /** Computes a deterministic holder ClassId from a contributing class. No scope resolution. */
  private fun holderClassId(contributingClassId: ClassId): ClassId =
    MetroContributions.holderClassId(contributingClassId, maxGeneratedClassNameLength)

  @ExperimentalTopLevelDeclarationsGenerationApi
  override fun getTopLevelClassIds(): Set<ClassId> {
    if (!generateContributionProviders) return emptySet()

    // Avoid annotation resolution here — in the IDE this runs during
    // FirExtensionDeclarationsSymbolProvider's cache init and re-entering it causes a
    // StackOverflowError. Filtering is handled in getHolder() at each usage site.
    val contributingClasses =
      session.predicateBasedProvider
        .getSymbolsByPredicate(session.predicates.contributesBindingLikeAnnotationsPredicate)
        .filterIsInstance<FirClassSymbol<*>>()

    val ids =
      contributingClasses.mapTo(mutableSetOf()) { contributingClass ->
        val classId = holderClassId(contributingClass.classId)
        contributionHolders.getOrCompute(classId) {
          ContributionsHolder(
            contributingClassId = contributingClass.classId,
            contributingClassSymbol = contributingClass,
          )
        }
        classId
      }

    for (wrapperId in session.metroFirCaches.contributingFunctionClassIds) {
      val id = holderClassId(wrapperId)
      functionHolderSources.getValue(id, wrapperId)
      ids += id
    }

    return ids
  }

  @ExperimentalTopLevelDeclarationsGenerationApi
  override fun generateTopLevelClassLikeDeclaration(classId: ClassId): FirClassLikeSymbol<*>? {
    if (getHolder(classId) == null) return null

    return createTopLevelClass(classId, Keys.ContributionProviderHolderDeclaration) {
        modality = Modality.ABSTRACT
      }
      .apply {
        buildHiddenFromObjCAnnotation(session)?.let { replaceAnnotationsSafe(session, listOf(it)) }
        markAsDeprecatedHidden(session)
      }
      .symbol
  }

  private fun findContributions(contributingSymbol: FirClassSymbol<*>): Set<Contribution>? {
    val contributesToAnnotations = session.classIds.contributesToAnnotations
    val contributesBindingAnnotations = session.classIds.contributesBindingAnnotations
    val contributesIntoSetAnnotations = session.classIds.contributesIntoSetAnnotations
    val contributesIntoMapAnnotations = session.classIds.contributesIntoMapAnnotations
    val contributions = mutableSetOf<Contribution>()
    for (annotation in
      contributingSymbol.resolvedCompilerAnnotationsWithClassIds.filter { it.isResolved }) {
      val annotationClassId = annotation.toAnnotationClassIdSafe(session) ?: continue
      when (annotationClassId) {
        in contributesToAnnotations -> {
          contributions += Contribution.ContributesTo(contributingSymbol.classId)
        }
        in contributesBindingAnnotations -> {
          val resolve = { resolveBindingAnnotations(contributingSymbol, annotation) }
          contributions +=
            if (annotation.isKiaIntoMultibinding(session)) {
              Contribution.ContributesIntoSetBinding(contributingSymbol, annotation, resolve) {
                listOf(buildIntoSetAnnotation(), buildBindsAnnotation())
              }
            } else {
              Contribution.ContributesBinding(contributingSymbol, annotation, resolve) {
                listOf(buildBindsAnnotation())
              }
            }
        }
        in contributesIntoSetAnnotations -> {
          contributions +=
            Contribution.ContributesIntoSetBinding(
              contributingSymbol,
              annotation,
              { resolveBindingAnnotations(contributingSymbol, annotation) },
            ) {
              listOf(buildIntoSetAnnotation(), buildBindsAnnotation())
            }
        }
        in contributesIntoMapAnnotations -> {
          contributions +=
            Contribution.ContributesIntoMapBinding(
              contributingSymbol,
              annotation,
              { resolveBindingAnnotations(contributingSymbol, annotation) },
            ) {
              listOf(buildIntoMapAnnotation(), buildBindsAnnotation())
            }
        }
        in session.classIds.customContributesIntoSetAnnotations -> {
          // For custom contributes annotations, map key is always on the class (not on a
          // binding type ref), so we can check it directly without full bound type resolution.
          val resolve = { resolveBindingAnnotations(contributingSymbol, annotation) }
          contributions +=
            if (
              contributingSymbol.injectedFunctionSource == null &&
                contributingSymbol.mapKeyAnnotation(session) != null
            ) {
              Contribution.ContributesIntoMapBinding(contributingSymbol, annotation, resolve) {
                listOf(buildIntoMapAnnotation(), buildBindsAnnotation())
              }
            } else {
              Contribution.ContributesIntoSetBinding(contributingSymbol, annotation, resolve) {
                listOf(buildIntoSetAnnotation(), buildBindsAnnotation())
              }
            }
        }
      }
    }

    return if (contributions.isEmpty()) {
      null
    } else {
      contributions
    }
  }

  override fun getCallableNamesForClass(
    classSymbol: FirClassSymbol<*>,
    context: MemberGenerationContext,
  ): Set<Name> {
    if (
      classSymbol.name == MetroIds.Names.BindsMirrorClass &&
        mirrorClassesToGenerate.getValueIfComputed(classSymbol.classId) != null
    ) {
      return setOf(SpecialNames.INIT)
    }

    // Private constructor for holder classes
    if (generateContributionProviders && getHolder(classSymbol.classId) != null) {
      return setOf(SpecialNames.INIT)
    }

    // Generate provides function names for nested contribution interfaces inside holder classes
    if (classSymbol.hasOrigin(session, Keys.MetroContributionClassDeclaration)) {
      val holderClassId = classSymbol.classId.outerClassId ?: return emptySet()
      val holderInfo = getHolder(holderClassId) ?: return emptySet()
      val scopeClassId = holderInfo.scopeForContainer(classSymbol.classId) ?: return emptySet()
      val contributions = holderInfo.bindingContributions(scopeClassId)
      return buildSet {
        add(SpecialNames.INIT)
        // Add synthetic scoped provider function if needed
        if (contributions.needsSyntheticScopedProvider()) {
          add(
            syntheticScopedFunctionName(
              holderInfo.contributingClassSymbol,
              classSymbol.classId,
              scopeClassId,
            ),
          )
        }
        addAll(contributions.providersByName(classSymbol.classId, scopeClassId).keys)
      }
    }

    return emptySet()
  }

  override fun generateConstructors(context: MemberGenerationContext): List<FirConstructorSymbol> {
    if (
      context.owner.name == MetroIds.Names.BindsMirrorClass &&
        mirrorClassesToGenerate.getValueIfComputed(context.owner.classId) != null
    ) {
      return listOf(createDefaultPrivateConstructor(context.owner, Keys.Default).symbol)
    }

    // Private constructor for holder classes
    if (generateContributionProviders && getHolder(context.owner.classId) != null) {
      return listOf(createDefaultPrivateConstructor(context.owner, Keys.Default).symbol)
    }

    // Private constructor for nested contribution interfaces inside holder classes
    if (
      context.owner.hasOrigin(session, Keys.MetroContributionClassDeclaration) &&
        getHolder(context.owner.classId.outerClassId ?: return emptyList()) != null
    ) {
      return listOf(createDefaultPrivateConstructor(context.owner, Keys.Default).symbol)
    }

    return emptyList()
  }

  override fun generateFunctions(
    callableId: CallableId,
    context: MemberGenerationContext?,
  ): List<FirNamedFunctionSymbol> {
    if (context == null) return emptyList()
    if (!context.owner.hasOrigin(session, Keys.MetroContributionClassDeclaration))
      return emptyList()

    val holderClassId = context.owner.classId.outerClassId ?: return emptyList()
    val holderInfo = getHolder(holderClassId) ?: return emptyList()
    val scopeClassId = holderInfo.scopeForContainer(context.owner.classId) ?: return emptyList()

    val contributingClassSymbol = holderInfo.contributingClassSymbol
    val contributions = holderInfo.bindingContributions(scopeClassId)
    val useSyntheticScoped = contributions.needsSyntheticScopedProvider()

    // Check if this is the synthetic scoped provider function
    if (
      useSyntheticScoped &&
        callableId.callableName ==
          syntheticScopedFunctionName(contributingClassSymbol, context.owner.classId, scopeClassId)
    ) {
      return listOf(generateSyntheticScopedFunction(context, contributions.first(), callableId))
    }

    val providers = contributions.providersByName(context.owner.classId, scopeClassId)
    val matchingContribution = providers[callableId.callableName] ?: return emptyList()

    // Resolve bound type for the return type
    val boundType = matchingContribution.resolveBoundType() ?: contributingClassSymbol.defaultType()

    val sourceFunction = contributingClassSymbol.injectedFunctionSource
    val function =
      if (sourceFunction != null) {
        generateFunctionProvider(sourceFunction, context.owner, callableId, boundType)
      } else if (useSyntheticScoped) {
        // Each wrapper requests the same qualified scoped instance.
        val qualifierName = syntheticScopedQualifierName(contributingClassSymbol.classId)
        generateContributionFunction(
            contributingClassSymbol = contributingClassSymbol,
            owner = context.owner,
            returnType = boundType,
            callableId = callableId,
          ) {
            val param =
              buildSimpleValueParameter(
                  name = MetroIds.Names.instance,
                  type = syntheticScopedType(contributions.first()).toFirResolvedTypeRef(),
                  containingFunctionSymbol = this.symbol,
                )
                .apply {
                  replaceAnnotationsSafe(
                    session,
                    annotations + listOf(buildNamedAnnotation(qualifierName)),
                  )
                }
            valueParameters += param
          }
          .also { it.isContributionProviderWrapper = true }
      } else {
        // A direct provider takes the constructor and member injection inputs and the class scope.
        val parameters =
          contributingClassSymbol
            .findInjectLikeConstructors(session)
            .firstOrNull()
            ?.constructor
            ?.valueParameterSymbols
            .orEmpty()
        val inputs = parameters.map { MetroFirValueParameter(session, it) }
        generateContributionFunction(
          contributingClassSymbol = contributingClassSymbol,
          owner = context.owner,
          returnType = boundType,
          callableId = callableId,
        ) {
          copyParameters(
            functionBuilder = this,
            sourceParameters = inputs,
            // IR copies and remaps generic default expressions.
            copyParameterDefaults = contributingClassSymbol.typeParameterSymbols.isEmpty(),
          ) { original ->
            // Force a resolved type ref. The source constructor's value parameters can still be at
            // ANNOTATION_ARGUMENTS under LL FIR, so copying their returnTypeRef directly would
            // leave a FirUserTypeRef on the generated parameter and crash later argument
            // resolution. Use the symbol's resolvedReturnTypeRef to preserve the declared type
            // (including Provider/Lazy wrappers) — typeKey.type strips those.
            this.returnTypeRef = original.symbol.resolvedReturnTypeRef
          }
          addContributionMemberParameters(this, contributingClassSymbol, inputs)
        }
      }

    // Add annotations
    val functionAnnotations = buildList {
      // @Provides
      add(buildProvidesAnnotation())

      if (matchingContribution !is Contribution.ContributesIntoSetBinding) {
        add(
          buildMetroContributionAnnotation(
            buildClassReference(session, scopeClassId),
            matchingContribution.annotation.priority(session),
          ),
        )
      }

      // @IntoSet / @IntoMap if applicable
      when (matchingContribution) {
        is Contribution.ContributesIntoSetBinding -> add(buildIntoSetAnnotation())
        is Contribution.ContributesIntoMapBinding -> {
          add(buildIntoMapAnnotation())
          // Copy map key annotation (already resolved on the contribution)
          val mapKey = matchingContribution.mapKey
          mapKey?.fir?.expectAsOrNull<FirAnnotationCall>()?.let { mapKeyFirAnnotation ->
            // For implicit class keys (@MapKey(implicitClassKey = true)), the annotation
            // value is Nothing::class (sentinel) or absent. Build a new annotation with the
            // contributing class as the value instead of copying the sentinel.
            var added = false
            if (sourceFunction == null && mapKey.hasImplicitClassKey(session)) {
              val valueExpr = mapKey.mapKeyClassValueExpression()
              val valueClassId = valueExpr?.resolveClassId(session) ?: StandardClassIds.Nothing
              if (valueClassId == StandardClassIds.Nothing) {
                // It's the sentinel or omitted, so use the annotated class
                mapKeyFirAnnotation.toAnnotationClass(session)?.let { mapKeyClass ->
                  add(
                    buildSimpleAnnotation { mapKeyClass.symbol }
                      .apply {
                        replaceArgumentMapping(
                          buildAnnotationArgumentMapping {
                            mapping[StandardNames.DEFAULT_VALUE_PARAMETER] =
                              buildClassReference(session, contributingClassSymbol.classId)
                          },
                        )
                      },
                  )
                  added = true
                }
              } else {
                // Explicit value provided, just copy below
              }
            } else {
              // Regular map key, copy below
            }

            if (!added) {
              add(
                buildAnnotationCallCopy(mapKeyFirAnnotation) {
                  source = mapKeyFirAnnotation.generatedSource()
                  containingDeclarationSymbol = function.symbol
                },
              )
            }
          }
        }
        is Contribution.ContributesBinding -> {}
      }

      // Scope annotation only on direct provides (not wrappers — the synthetic handles scoping)
      if (!useSyntheticScoped) {
        contributingClassSymbol.resolvedCompilerAnnotationsWithClassIds
          .scopeAnnotations(session)
          .firstOrNull()
          ?.fir
          ?.expectAsOrNull<FirAnnotationCall>()
          ?.let {
            add(
              buildAnnotationCallCopy(it) {
                source = it.generatedSource()
                containingDeclarationSymbol = function.symbol
              },
            )
          }
      }

      // Copy the contribution's qualifier unless ignoreQualifier is set. For functions we already
      // applied that flag when resolving the qualifier for the provider name.
      if (sourceFunction != null || !matchingContribution.annotation.ignoresQualifier(session)) {
        matchingContribution.qualifier?.fir?.expectAsOrNull<FirAnnotation>()?.let {
          val anno =
            if (it is FirAnnotationCall) {
              buildAnnotationCallCopy(it) {
                source = it.generatedSource()
                containingDeclarationSymbol = function.symbol
              }
            } else {
              // External decl we're copying from
              buildAnnotationCopy(it) {
                source = it.generatedSource()
              }
            }
          add(anno)
        }
      }
    }
    function.replaceAnnotationsSafe(session, function.annotations + functionAnnotations)

    return listOf(function.symbol as FirNamedFunctionSymbol)
  }

  private fun generateFunctionProvider(
    source: FirNamedFunctionSymbol,
    owner: FirClassSymbol<*>,
    callableId: CallableId,
    boundType: ConeKotlinType,
  ): FirFunction {
    // The graph supplies context parameters as ordinary inputs before the value parameters.
    val inputs = source.contextParameterSymbols + source.valueParameterSymbols
    val names = FunctionInputNames(inputs)
    return with(session.compatContext) {
        createMemberFunction(owner, Keys.Default, callableId.callableName, boundType) {
          setFunctionFlagsCompat(suspend = source.isSuspend(session))
          for (input in inputs) {
            valueParameter(
              names.allocate(MetroFirValueParameter(session, input)),
              typeProvider = { input.resolvedReturnType },
              key = Keys.RegularParameter,
              hasDefaultValue = input.hasMetroDefault(session),
            )
          }
        }
      }
      .apply {
        for ([parameter, input] in valueParameters.zip(inputs)) {
          parameter.replaceAnnotationsSafe(session, input.resolvedCompilerAnnotationsWithClassIds)
          if (parameter.defaultValue != null) {
            // IR copies the default expression and remaps its references to the provider inputs.
            parameter.replaceDefaultValue(buildSafeDefaultValueStub(session))
          }
        }
      }
  }

  @OptIn(SymbolInternals::class)
  private fun generateContributionFunction(
    contributingClassSymbol: FirClassSymbol<*>,
    owner: FirClassSymbol<*>,
    returnType: ConeKotlinType,
    callableId: CallableId,
    body: CompatContext.FunctionBuilderScope.() -> Unit,
  ): FirFunction {
    return generateMemberFunction(
      owner = owner,
      returnTypeProvider = { parameters ->
        substitutor(contributingClassSymbol, parameters.map { it.toConeType() }, session)
          .substituteOrSelf(returnType)
      },
      callableId = callableId,
    ) {
      val functionSymbol = symbol
      for (parameter in contributingClassSymbol.typeParameterSymbols) {
        typeParameters +=
          buildTypeParameterCopy(parameter.fir) {
            symbol = FirTypeParameterSymbol()
            containingDeclarationSymbol = functionSymbol
            variance = Variance.INVARIANT
          }
      }

      val typeSubstitutor =
        substitutor(contributingClassSymbol, typeParameters.map { it.toConeType() }, session)
      for ([original, copied] in contributingClassSymbol.typeParameterSymbols.zip(typeParameters)) {
        val bounds =
          original.resolvedBounds.map {
            typeSubstitutor.substituteOrSelf(it.coneType).toFirResolvedTypeRef()
          }
        copied.replaceBounds(bounds)
      }

      body()

      // Constructor and inherited member dependencies must use the provider's type parameters.
      for (parameter in valueParameters) {
        val type = typeSubstitutor.substituteOrSelf(parameter.returnTypeRef.coneType)
        parameter.replaceReturnTypeRef(type.toFirResolvedTypeRef())
      }
    }
  }

  /**
   * A synthetic scoped provider uses `Any?` for a non-generic class. For a generic class it uses
   * the first bound type in the container's scope. FIR checks that this type carries every class
   * type parameter. Metro can then infer the type arguments without exposing an internal class in
   * the public signature.
   */
  private fun syntheticScopedType(contribution: Contribution.BindingContribution): ConeKotlinType {
    val contributingClassSymbol = contribution.annotatedType
    if (contributingClassSymbol.typeParameterSymbols.isEmpty()) {
      return session.builtinTypes.nullableAnyType.coneType
    }

    return contribution.resolveBoundType()
      ?: reportCompilerBug("No bound type for ${contributingClassSymbol.classId}")
  }

  /** Generates the qualified provider that shares scoped instances between contributions. */
  private fun generateSyntheticScopedFunction(
    context: MemberGenerationContext,
    contribution: Contribution.BindingContribution,
    callableId: CallableId,
  ): FirNamedFunctionSymbol {
    val contributingClassSymbol = contribution.annotatedType
    val qualifierName = syntheticScopedQualifierName(contributingClassSymbol.classId)

    // Get the @Inject constructor parameters
    val injectConstructor =
      contributingClassSymbol.findInjectLikeConstructors(session).firstOrNull()

    val constructorParams =
      injectConstructor?.constructor?.valueParameterSymbols.orEmpty().map {
        MetroFirValueParameter(session, it)
      }

    val function =
      generateContributionFunction(
        contributingClassSymbol = contributingClassSymbol,
        owner = context.owner,
        returnType = syntheticScopedType(contribution),
        callableId = callableId,
      ) {
        copyParameters(
          functionBuilder = this,
          sourceParameters = constructorParams,
          // IR copies and remaps generic default expressions.
          copyParameterDefaults = contributingClassSymbol.typeParameterSymbols.isEmpty(),
        )
        addContributionMemberParameters(this, contributingClassSymbol, constructorParams)
      }

    // Add @Provides + scope + @Named qualifier
    val functionAnnotations = buildList {
      add(buildProvidesAnnotation())
      // Scope annotation goes on the synthetic function
      contributingClassSymbol.resolvedCompilerAnnotationsWithClassIds
        .scopeAnnotations(session)
        .firstOrNull()
        ?.fir
        ?.expectAsOrNull<FirAnnotationCall>()
        ?.let {
          add(
            buildAnnotationCallCopy(it) {
              source = it.generatedSource()
              containingDeclarationSymbol = function.symbol
            },
          )
        }
      // @Named qualifier for the synthetic binding
      add(buildNamedAnnotation(qualifierName))
    }
    function.replaceAnnotationsSafe(session, function.annotations + functionAnnotations)

    return function.symbol as FirNamedFunctionSymbol
  }

  /** Appends member dependencies in the same order used by the generated injection calls. */
  private fun addContributionMemberParameters(
    functionBuilder: CompatContext.FunctionBuilderScope,
    contributingClassSymbol: FirClassSymbol<*>,
    constructorParams: List<MetroFirValueParameter>,
  ) {
    if (contributingClassSymbol.classKind != ClassKind.CLASS) {
      return
    }
    // Reuse factory member discovery to keep inherited members and parameter names consistent.
    val injectedClass =
      InjectedClassFirGenerator.InjectedClass(
        session = session,
        classSymbol = contributingClassSymbol,
        isConstructorInjected = true,
        constructorParameters = constructorParams,
        isAssistedInject = false,
      )
    val memberParameters = injectedClass.memberParameters(session)
    if (memberParameters.isEmpty()) {
      return
    }
    // Resolve inherited type parameters against the contributing class's concrete supertypes.
    val substitutor =
      substitutorByMap(
        buildFullSubstitutionMap(contributingClassSymbol, emptyMap(), session),
        session,
      )
    for (parameter in memberParameters) {
      // Keep declared wrappers so eager member dependencies still participate in cycle checks.
      val memberType = substitutor.substituteOrSelf(parameter.contextKey.originalType(session))
      val valueParameter =
        buildSimpleValueParameter(
          name = parameter.name,
          type = memberType.toFirResolvedTypeRef(),
          containingFunctionSymbol = functionBuilder.symbol,
        )
      val annotations = buildList {
        parameter.symbol.resolvedCompilerAnnotationsWithClassIds
          .annotationsIn(session, session.classIds.optionalBindingAnnotations)
          .forEach { add(buildAnnotationCopy(it) {}) }
        // The member model also captures qualifiers declared on the property.
        parameter.contextKey.typeKey.qualifier?.let {
          add(buildAnnotationCopy(it.fir) {})
        }
      }
      valueParameter.replaceAnnotationsSafe(session, annotations)
      functionBuilder.valueParameters += valueParameter
    }
  }

  /** Allocate names in declaration order for both callable discovery and function generation. */
  private fun List<Contribution.BindingContribution>.providersByName(
    containerClassId: ClassId,
    scopeClassId: ClassId,
  ): Map<Name, Contribution.BindingContribution> = buildMap {
    for (contribution in this@providersByName) {
      val name = providesFunctionName(contribution, containerClassId, scopeClassId, keys)
      put(name, contribution)
    }
  }

  /** Compute a unique function name for a binding contribution. */
  private fun providesFunctionName(
    contribution: Contribution.BindingContribution,
    containerClassId: ClassId,
    scopeClassId: ClassId,
    taken: Set<Name>,
  ): Name {
    val contributingClassSymbol = contribution.annotatedType
    val baseName = contributingClassSymbol.classId.contributionSimpleName()

    // Resolve the bound type to disambiguate multiple bindings from the same class
    val boundType = contribution.resolveBoundType()
    val boundSuffix =
      if (boundType != null) {
        val boundClassId = boundType.toRegularClassSymbol(session)?.classId
        val boundName = boundClassId?.contributionSimpleName() ?: ""
        val nullableSuffix = if (boundType.isMarkedNullable) "Nullable" else ""
        "As$nullableSuffix$boundName"
      } else {
        ""
      }

    // Include contribution type prefix to disambiguate binding vs intoSet vs intoMap
    val prefix =
      when (contribution) {
        is Contribution.ContributesBinding -> "provide"
        is Contribution.ContributesIntoSetBinding -> "provideIntoSet"
        is Contribution.ContributesIntoMapBinding -> "provideIntoMap"
      }

    // Include qualifier and map key hashes to disambiguate multiple contributions with the same
    // bound type but different qualifiers or map keys (e.g., two @ContributesIntoSet with
    // different @Named qualifiers on the explicit binding type).
    val annotationSuffix = buildString {
      contribution.qualifier?.hashCode()?.toUInt()?.let(::append)
      contribution.mapKey?.hashCode()?.toUInt()?.let(::append)
    }

    val effectiveBoundType = boundType ?: contributingClassSymbol.defaultType()
    val effectiveBoundClassId =
      effectiveBoundType.toRegularClassSymbol(session)?.classId ?: contributingClassSymbol.classId
    val mapKey = contribution.mapKey
    val implicitMapKeyClass =
      if (
        contributingClassSymbol.injectedFunctionSource == null &&
          mapKey?.hasImplicitClassKey(session) == true
      ) {
        val valueClass =
          mapKey.mapKeyClassValueExpression()?.resolveClassId(session) ?: StandardClassIds.Nothing
        if (valueClass == StandardClassIds.Nothing) contributingClassSymbol.classId else null
      } else {
        null
      }
    return contributionProviderFunctionName(
      parentClassId = containerClassId,
      legacyName = "$prefix$baseName$boundSuffix$annotationSuffix",
      contributingClassId = contributingClassSymbol.classId,
      scopeClassId = scopeClassId,
      kind =
        when (contribution) {
          is Contribution.ContributesBinding -> "binding"
          is Contribution.ContributesIntoSetBinding -> "set"
          is Contribution.ContributesIntoMapBinding -> "map"
        },
      boundClassId = effectiveBoundClassId,
      nullable = effectiveBoundType.isMarkedNullable,
      boundType = { session.metroFirBuiltIns.typeReader.typeIdentity(effectiveBoundType) },
      qualifier =
        contribution.qualifier?.let { qualifier ->
          { qualifier.identity }
        },
      mapKey =
        mapKey?.let { key ->
          { key.identity.withImplicitClassKey(implicitMapKeyClass?.asString()) }
        },
      taken = taken,
      maxBytes = maxGeneratedClassNameLength,
    )
  }

  /**
   * Resolves qualifier and map key annotations for a binding contribution, checking the explicit
   * binding type ref first and falling back to the contributing declaration.
   */
  private fun resolveBindingAnnotations(
    contributingClassSymbol: FirClassSymbol<*>,
    annotation: FirAnnotation,
  ): Contribution.BindingAnnotations {
    val [boundTypeRef, defaultBindingQualifier] =
      resolveBoundTypeRef(contributingClassSymbol, annotation)
    val boundTypeAnnotations = boundTypeRef?.annotations
    val source = contributingClassSymbol.injectedFunctionSource
    val declarationAnnotations =
      (source ?: contributingClassSymbol).resolvedCompilerAnnotationsWithClassIds
    val isFunctionSet =
      source != null &&
        annotation.toAnnotationClassIdSafe(session) in
          session.classIds.functionSetContributionAnnotations

    // Function provider names must distinguish qualified and unqualified contributions.
    val qualifier =
      if (source != null && annotation.ignoresQualifier(session)) {
        null
      } else {
        boundTypeAnnotations?.qualifierAnnotation(session)
          ?: defaultBindingQualifier
          ?: declarationAnnotations.qualifierAnnotation(session)
      }

    return Contribution.BindingAnnotations(
      qualifier = qualifier,
      mapKey =
        when {
          isFunctionSet -> null
          source != null && annotation.bindingArgument(session) == null ->
            source.mapKeyAnnotation(session)
          else ->
            boundTypeAnnotations?.mapKeyAnnotation(session)
              ?: declarationAnnotations.mapKeyAnnotation(session)
        },
    )
  }

  /** Resolve the type for provider signatures and names. Keep the original ref for annotations. */
  private fun Contribution.BindingContribution.resolveBoundType(): ConeKotlinType? {
    val ref = resolveBoundTypeRef(annotatedType, annotation).first ?: return null
    return ref.coneTypeOrNull ?: annotatedType.contributionResolver(session)?.resolveType(ref)
  }

  /**
   * Returns the binding's type ref with its qualifier and map key annotations. The ref may still be
   * unresolved when the holder is requested first. A `@DefaultBinding` mirror can carry its
   * qualifier on the function, so we return that qualifier separately.
   */
  private fun resolveBoundTypeRef(
    contributingClassSymbol: FirClassSymbol<*>,
    annotation: FirAnnotation,
  ): Pair<FirTypeRef?, MetroFirAnnotation?> {
    // Try explicit binding argument (Metro's binding() API and Anvil's boundType KClass)
    explicitBindingTypes.getValueIfComputed(annotation)?.let {
      return it to null
    }

    // The holder can be requested before the contributing class's nested declarations.
    val resolver = contributingClassSymbol.contributionResolver(session)
    val explicit = annotation.resolvedBindingArgument(session, resolver)
    if (explicit != null) {
      return explicit to null
    }

    contributingClassSymbol.injectedFunctionSource?.let {
      return it.resolvedReturnTypeRef to null
    }

    // Collect non-Any supertypes
    val supertypes =
      contributingClassSymbol.resolvedSuperTypeRefs.filter {
        it.coneType.toRegularClassSymbol(session)?.classId != StandardClassIds.Any
      }

    // Check supertypes for @DefaultBinding — matches IR's resolveDefaultBinding behavior
    for (superTypeRef in supertypes) {
      val supertypeSymbol = superTypeRef.coneType.toRegularClassSymbol(session) ?: continue
      val classId = supertypeSymbol.classId
      val result =
        defaultBindingTypeKeyCache.getOrCompute(classId) {
          supertypeSymbol.resolveDefaultBindingTypeKey(session)
        }
      if (result != null) {
        return result.typeRef to result.qualifier
      }
    }

    // Fall back to single non-Any supertype
    return supertypes.singleOrNull() to null
  }

  override fun getNestedClassifiersNames(
    classSymbol: FirClassSymbol<*>,
    context: NestedClassGenerationContext,
  ): Set<Name> {
    if (context.owner.hasOrigin(session, Keys.MetroContributionClassDeclaration)) {
      // Contribution provider objects inside holder classes don't need a binding mirror
      val parentClassId = classSymbol.classId.outerClassId
      if (parentClassId != null && getHolder(parentClassId) != null) {
        return emptySet()
      }

      // Metro contribution class that needs a binding mirror IFF it's not a @ContributesTo (or an
      // external supertype-style contribution target). The latter are pure supertype contributors -
      // they don't carry @Binds, so a BindsMirror would be empty noise.
      val parentClassSymbol =
        context.owner.parentsWithSelf(session).drop(1).firstOrNull { it is FirClassSymbol }

      val isSupertypeContribution =
        parentClassSymbol?.let {
          it.isAnnotatedWithAny(session, session.classIds.contributesToAnnotations) ||
            externalScopesFor(it.classId).isNotEmpty()
        } ?: false

      val canReadContributionDirectly =
        useDirectBindingDeclarations && classSymbol.isEffectivelyPublicInRawFir(session)
      return if (!isSupertypeContribution && !canReadContributionDirectly) {
        mirrorClassesToGenerate.getValue(
          classSymbol.classId.createNestedClassId(MetroIds.Names.BindsMirrorClass),
          Unit,
        )
        setOf(MetroIds.Names.BindsMirrorClass)
      } else {
        emptySet()
      }
    }

    // The composite registers each nested name after this callback returns.
    // Without a separate provider holder, the wrapper owns its runtime containers.
    val wrapperOwnsContainers =
      !generateContributionProviders && classSymbol.injectedFunctionSource != null
    if (
      wrapperOwnsContainers &&
        classSymbol.isAnnotatedWithAny(session, session.classIds.functionContributionAnnotations)
    ) {
      contributionHolders.getOrCompute(classSymbol.classId) {
        ContributionsHolder(classSymbol.classId, classSymbol)
      }
    }

    val contributionHolder = getHolder(classSymbol.classId)

    if (contributionHolder != null) {
      // Generate one nested binding container object per scope.
      // Resolve scope identities before computing their names. A shortened container name cannot
      // be decoded back to a scope's short name.
      return contributionHolder.containerScopes().keys.mapToSet { it.shortClassName }
    }

    // Don't generate nested classes for binding container classes
    if (classSymbol.isBindingContainer(session)) {
      return emptySet()
    }

    if (classSymbol.usesContributionProviderPath(session)) {
      // When generating contribution providers, only generate nested classes for ContributesTo
      // (binding contributions are generated as top-level holder classes instead).
      // Classes that don't skip factory (e.g. extension-generated top-level classes,
      // @ExposeImplBinding) fall through to the standard nested contribution path.
      val contributions = findContributions(classSymbol)
      val resolver = with(session.compatContext) { context.typeResolverCompat() }

      // Resolve explicit binding types while Kotlin's resolver for this class is available.
      if (resolver != null && contributions != null) {
        val ownerResolver = typeResolverFactory.forOwner(classSymbol, resolver)

        for (binding in contributions.filterIsInstance<Contribution.BindingContribution>()) {
          val annotation = binding.annotation
          if (explicitBindingTypes.getValueIfComputed(annotation) != null) {
            continue
          }

          val argument = annotation.resolvedBindingArgument(session, ownerResolver)
          val resolved = argument?.resolveInOwner(resolver) ?: continue
          explicitBindingTypes.getValue(annotation, resolved)
        }
      }

      val hasContributesTo = contributions?.any { it is Contribution.ContributesTo } == true
      // Still need the nested contribution classes for ContributesTo
      return if (hasContributesTo) {
        contributingClassToScopedContributions.getValue(classSymbol, resolver).keys
      } else {
        emptySet()
      }
    }

    val nativeNames =
      contributingClassToScopedContributions
        .getValue(classSymbol, with(session.compatContext) { context.typeResolverCompat() })
        .keys
    val externalNames = externalScopesFor(classSymbol.classId).keys
    return if (externalNames.isEmpty()) {
      nativeNames
    } else {
      nativeNames + externalNames
    }
  }

  /**
   * Assumes we are calling this on an annotation's 'scope' argument value -- used in contexts where
   * we can't resolve the scope argument to get the full classId
   */
  private fun FirGetClassCall?.scopeName(session: FirSession): String? {
    return this?.argument
      ?.toReference(session)
      ?.expectAsOrNull<FirSimpleNamedReference>()
      ?.name
      ?.identifier
  }

  private fun sourceContributionName(
    contributingClassId: ClassId,
    scopeArgument: FirGetClassCall,
    resolvedScopeClassId: ClassId?,
  ): Name {
    val referencedScopeClassId = scopeArgument.referencedClassId()
    if (
      referencedScopeClassId != null &&
        (resolvedScopeClassId == null || referencedScopeClassId == resolvedScopeClassId)
    ) {
      return MetroContributions.metroContributionName(referencedScopeClassId)
    }

    if (resolvedScopeClassId != null) {
      // Typealiases use their target's short name without changing the generated name of ordinary
      // source contributions.
      return MetroContributions.metroContributionNameFromSuffix(
        resolvedScopeClassId.shortClassName.asString(),
      )
    }

    val scopeName = scopeArgument.scopeName(session)
    if (scopeName != null) {
      return MetroContributions.metroContributionNameFromSuffix(scopeName)
    }

    return reportCompilerBug(
      "Could not get scope name for ${scopeArgument.render()} on class $contributingClassId",
    )
  }

  override fun generateNestedClassLikeDeclaration(
    owner: FirClassSymbol<*>,
    name: Name,
    context: NestedClassGenerationContext,
  ): FirClassLikeSymbol<*>? {
    if (name == MetroIds.Names.BindsMirrorClass) {
      return createNestedClass(owner, name, Keys.BindingMirrorClassDeclaration) {
          modality = Modality.ABSTRACT
        }
        .apply { markAsDeprecatedHidden(session) }
        .symbol
    }

    // Generate nested contribution binding container objects inside holder classes
    val contributionHolder = getHolder(owner.classId)
    if (contributionHolder != null) {
      val containerClassId = owner.classId.createNestedClassId(name)
      val containerScope = contributionHolder.scopeForContainer(containerClassId) ?: return null

      // The generated holder has no imports. Use the scope resolved in the contributing class.
      val scopeArg = buildClassReference(session, containerScope)

      return createNestedClass(
          owner,
          name = name,
          key = Keys.MetroContributionClassDeclaration,
          classKind = ClassKind.OBJECT,
        ) {}
        .apply {
          markAsDeprecatedHidden(session)
          contributionTarget =
            ContributionTarget(contributionHolder.contributingClassId, containerScope)

          // Downstream compilations read these annotations from the binary.
          val allAnnotations = buildList {
            add(buildMetroContributionAnnotation(scopeArg))
            // @Origin(<ContributingClass>::class, context = "contribution_provider")
            add(
              buildOriginAnnotation(
                contributionHolder.contributingClassId,
                context = MetroIds.StringNames.CONTRIBUTION_PROVIDER_ORIGIN_CONTEXT,
              ),
            )
            // @BindingContainer
            add(buildBindingContainerAnnotation())
            if (!session.metroFirBuiltIns.options.generateClassesInIr) {
              // Legacy path: provider factories are generated in IR, not FIR.
              add(buildIROnlyFactoriesAnnotation())
            }
            // @ContributesTo(scope) — replaces are resolved from @Origin in IR via the
            // original contributing class's @ContributesBinding annotations
            if (generateContributionProviders) {
              add(buildContributesToAnnotation(scopeArg))
            }
          }
          replaceAnnotations(annotations + allAnnotations)
        }
        .symbol
    }

    if (!name.identifier.startsWith(MetroIds.StringNames.METRO_CONTRIBUTION_NAME_PREFIX)) {
      return null
    }

    // External interop targets: same style as @ContributesTo (interface extending the owner with a
    // synthesized @MetroContribution(scope) annotation)
    val externalScope = externalScopesFor(owner.classId)[name]
    if (externalScope != null) {
      return createMetroContributionClass(
        owner,
        name,
        scope = MarkerScope(externalScope, buildClassReference(session, externalScope)),
        superTypeProviders = listOf { owner.defaultType() },
      )
    }

    val contributions = findContributions(owner) ?: return null
    val generateAsContainer = contributions.none { it is Contribution.ContributesTo }
    return createMetroContributionClass(
      owner,
      name,
      scope = contributingClassToScopedContributions.getValueIfComputed(owner)?.get(name),
      superTypeProviders =
        contributions.mapNotNull { contribution ->
          if (contribution is Contribution.ContributesTo) {
            { contribution.origin.defaultType(emptyList()) }
          } else {
            null
          }
        },
      generateAsContainer = generateAsContainer,
    )
  }

  private fun createMetroContributionClass(
    owner: FirClassSymbol<*>,
    name: Name,
    scope: MarkerScope?,
    superTypeProviders: List<() -> ConeKotlinType> = emptyList(),
    generateAsContainer: Boolean = false,
  ): FirClassLikeSymbol<*> {
    return createNestedClass(
        owner,
        name = name,
        key = Keys.MetroContributionClassDeclaration,
        classKind = ClassKind.INTERFACE,
      ) {
        // annoyingly not implicit from the class kind
        modality = Modality.ABSTRACT
        superTypeProviders.forEach { superType(it()) }
      }
      .apply {
        markAsDeprecatedHidden(session)
        scope?.classId?.let { contributionTarget = ContributionTarget(owner.classId, it) }

        // Binary consumers still read the scope from @MetroContribution.
        replaceAnnotations(
          annotations +
            metroContributionAnnotations(owner.classId, scope?.argument, generateAsContainer),
        )
      }
      .symbol
  }

  private fun metroContributionAnnotations(
    originClassId: ClassId,
    scopeArg: FirGetClassCall?,
    generateAsContainer: Boolean,
  ): List<FirAnnotation> = buildList {
    add(buildMetroContributionAnnotation(scopeArg))
    // Newer binding contributions are routed as @BindingContainer instead of being merged
    // into the graph as a supertype, so that graphs don't accumulate one supertype per
    // contributing class.
    if (generateAsContainer) {
      add(buildBindingContainerAnnotation())
      add(buildOriginAnnotation(originClassId))
      add(buildComptimeOnlyAnnotation())
    }
  }

  private fun FirAnnotation.generatedSource() =
    with(session.compatContext) {
      source?.fakeElementCompat(pluginGeneratedSourceElementKind)
    }

  private fun buildBindsAnnotation(): FirAnnotation {
    return buildSimpleAnnotation { session.metroFirBuiltIns.bindsClassSymbol }
  }

  private fun buildIntoSetAnnotation(): FirAnnotation {
    return buildSimpleAnnotation { session.metroFirBuiltIns.intoSetClassSymbol }
  }

  private fun buildIntoMapAnnotation(): FirAnnotation {
    return buildSimpleAnnotation { session.metroFirBuiltIns.intoMapClassSymbol }
  }

  private fun buildProvidesAnnotation(): FirAnnotation {
    return buildSimpleAnnotation { session.metroFirBuiltIns.providesClassSymbol }
  }

  // Older runtimes only declare the scope parameter.
  private val supportsContributionPriority by lazy {
    val marker = session.metroFirBuiltIns.metroContributionClassSymbol
    val constructor = marker.primaryConstructorIfAny(session)
    constructor?.valueParameterSymbols.orEmpty().any { it.name == MetroIds.Names.priority }
  }

  private fun buildMetroContributionAnnotation(
    scope: FirGetClassCall?,
    priority: Int? = null,
  ): FirAnnotation {
    val annotation = buildSimpleAnnotation { session.metroFirBuiltIns.metroContributionClassSymbol }
    if (scope == null) {
      return annotation
    }

    annotation.replaceArgumentMapping(
      buildAnnotationArgumentMapping {
        mapping[MetroIds.Names.scope] = scope
        if (priority != null && supportsContributionPriority) {
          mapping[MetroIds.Names.priority] =
            buildLiteralExpression(
              source = null,
              kind = ConstantValueKind.Int,
              value = priority,
              setType = true,
            )
        }
      },
    )
    return annotation
  }

  private fun buildNamedAnnotation(name: String): FirAnnotation {
    val classId = ClassId(MetroIds.FqNames.metroRuntimePackage, Name.identifier("Named"))
    val namedSymbol =
      session.symbolProvider.getClassLikeSymbolByClassId(classId) as FirRegularClassSymbol
    return buildSimpleAnnotation { namedSymbol }
      .apply {
        replaceArgumentMapping(
          buildAnnotationArgumentMapping {
            mapping[Name.identifier("name")] =
              buildLiteralExpression(
                source = null,
                kind = ConstantValueKind.String,
                value = name,
                setType = true,
              )
          },
        )
      }
  }

  private fun buildIROnlyFactoriesAnnotation(): FirAnnotation {
    return buildSimpleAnnotation {
      session.symbolProvider.getClassLikeSymbolByClassId(MetroIds.ClassIds.irOnlyFactories)
        as FirRegularClassSymbol
    }
  }

  private fun buildBindingContainerAnnotation(): FirAnnotation {
    val classId = ClassId(MetroIds.FqNames.metroRuntimePackage, "BindingContainer".asName())
    return buildSimpleAnnotation {
      session.symbolProvider.getClassLikeSymbolByClassId(classId) as FirRegularClassSymbol
    }
  }

  private fun buildComptimeOnlyAnnotation(): FirAnnotation {
    return buildSimpleAnnotation {
      session.symbolProvider.getClassLikeSymbolByClassId(MetroIds.ClassIds.ComptimeOnly)
        as FirRegularClassSymbol
    }
  }

  private fun buildContributesToAnnotation(scopeArg: FirGetClassCall): FirAnnotation {
    val classId = ClassId(MetroIds.FqNames.metroRuntimePackage, Name.identifier("ContributesTo"))
    return buildSimpleAnnotation {
      session.symbolProvider.getClassLikeSymbolByClassId(classId) as FirRegularClassSymbol
    }
      .apply {
        replaceArgumentMapping(
          buildAnnotationArgumentMapping { this.mapping[MetroIds.Names.scope] = scopeArg },
        )
      }
  }

  private fun buildOriginAnnotation(
    originClassId: ClassId,
    context: String? = null,
  ): FirAnnotation {
    val originAnnotationSymbol =
      session.symbolProvider.getClassLikeSymbolByClassId(MetroIds.ClassIds.metroOrigin)
        as FirRegularClassSymbol
    return buildSimpleAnnotation { originAnnotationSymbol }
      .apply {
        replaceArgumentMapping(
          buildAnnotationArgumentMapping {
            mapping[StandardNames.DEFAULT_VALUE_PARAMETER] =
              buildClassReference(session, originClassId)
            if (context != null) {
              mapping[MetroIds.Names.context] =
                buildLiteralExpression(
                  source = null,
                  kind = ConstantValueKind.String,
                  value = context,
                  setType = true,
                )
            }
          },
        )
      }
  }

  /**
   * Data class tracking a contribution provider holder class.
   *
   * @param contributingClassId The original @Inject class that has @ContributesBinding etc.
   * @param contributingClassSymbol The symbol for the contributing class.
   */
  private data class ContributionsHolder(
    val contributingClassId: ClassId,
    val contributingClassSymbol: FirClassSymbol<*>,
  )

  sealed interface Contribution {
    val origin: ClassId

    sealed interface BindingContribution : Contribution {
      // TODO make formatted name instead
      val callableName: String
      val annotatedType: FirClassSymbol<*>
      val annotation: FirAnnotation
      val buildAnnotations: () -> List<FirAnnotation>

      /**
       * A qualifier on the binding type takes precedence over one on the contributing declaration.
       */
      val qualifier: MetroFirAnnotation?

      /** The map key from the explicit binding type argument or the contributing declaration. */
      val mapKey: MetroFirAnnotation?
    }

    data class ContributesTo(override val origin: ClassId) : Contribution

    /**
     * Qualifier and map key annotations resolved from the binding type ref or contributing
     * declaration.
     */
    data class BindingAnnotations(
      val qualifier: MetroFirAnnotation?,
      val mapKey: MetroFirAnnotation?,
    )

    class ContributesBinding(
      override val annotatedType: FirClassSymbol<*>,
      override val annotation: FirAnnotation,
      resolveBindingAnnotations: () -> BindingAnnotations,
      override val buildAnnotations: () -> List<FirAnnotation>,
    ) : Contribution, BindingContribution {
      override val origin: ClassId = annotatedType.classId
      override val callableName: String = "binds"
      private val metaAnnotations by lazy(resolveBindingAnnotations)
      override val qualifier: MetroFirAnnotation?
        get() = metaAnnotations.qualifier

      override val mapKey: MetroFirAnnotation?
        get() = metaAnnotations.mapKey
    }

    class ContributesIntoSetBinding(
      override val annotatedType: FirClassSymbol<*>,
      override val annotation: FirAnnotation,
      resolveBindingAnnotations: () -> BindingAnnotations,
      override val buildAnnotations: () -> List<FirAnnotation>,
    ) : Contribution, BindingContribution {
      override val origin: ClassId = annotatedType.classId
      override val callableName: String = "bindIntoSet"
      private val metaAnnotations by lazy(resolveBindingAnnotations)
      override val qualifier: MetroFirAnnotation?
        get() = metaAnnotations.qualifier

      override val mapKey: MetroFirAnnotation?
        get() = metaAnnotations.mapKey
    }

    class ContributesIntoMapBinding(
      override val annotatedType: FirClassSymbol<*>,
      override val annotation: FirAnnotation,
      resolveBindingAnnotations: () -> BindingAnnotations,
      override val buildAnnotations: () -> List<FirAnnotation>,
    ) : Contribution, BindingContribution {
      override val origin: ClassId = annotatedType.classId
      override val callableName: String = "bindIntoMap"
      private val metaAnnotations by lazy(resolveBindingAnnotations)
      override val qualifier: MetroFirAnnotation?
        get() = metaAnnotations.qualifier

      override val mapKey: MetroFirAnnotation?
        get() = metaAnnotations.mapKey
    }
  }
}
