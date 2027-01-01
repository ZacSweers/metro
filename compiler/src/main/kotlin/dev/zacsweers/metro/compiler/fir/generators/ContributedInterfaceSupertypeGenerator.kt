// Copyright (C) 2025 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.fir.generators

import dev.zacsweers.metro.compiler.MetroIds
import dev.zacsweers.metro.compiler.api.ContributionHint
import dev.zacsweers.metro.compiler.api.ContributionProvider
import dev.zacsweers.metro.compiler.api.GraphContribution
import dev.zacsweers.metro.compiler.api.fir.FirContributionProvider
import dev.zacsweers.metro.compiler.calculateInitialCapacity
import dev.zacsweers.metro.compiler.compat.CompatTypeResolver
import dev.zacsweers.metro.compiler.compat.FirSupertypeGenerator
import dev.zacsweers.metro.compiler.computeOriginClassIdChain
import dev.zacsweers.metro.compiler.contributionsFor
import dev.zacsweers.metro.compiler.expectAsOrNull
import dev.zacsweers.metro.compiler.fir.annotationsIn
import dev.zacsweers.metro.compiler.fir.classIds
import dev.zacsweers.metro.compiler.fir.cliCached
import dev.zacsweers.metro.compiler.fir.firValues
import dev.zacsweers.metro.compiler.fir.forOwner
import dev.zacsweers.metro.compiler.fir.injectedFunctionSource
import dev.zacsweers.metro.compiler.fir.isAnnotatedWithAny
import dev.zacsweers.metro.compiler.fir.isBindingContainer
import dev.zacsweers.metro.compiler.fir.isExtensionGenerated
import dev.zacsweers.metro.compiler.fir.metroFirBuiltIns
import dev.zacsweers.metro.compiler.fir.metroFirCaches
import dev.zacsweers.metro.compiler.fir.originClassId
import dev.zacsweers.metro.compiler.fir.predicates
import dev.zacsweers.metro.compiler.fir.resolvedAdditionalScopesClassIds
import dev.zacsweers.metro.compiler.fir.resolvedExcludedClassIds
import dev.zacsweers.metro.compiler.fir.resolvedReplacedClassIds
import dev.zacsweers.metro.compiler.fir.resolvedScopeClassId
import dev.zacsweers.metro.compiler.fir.scopeArgument
import dev.zacsweers.metro.compiler.fir.trackFqNameLookup
import dev.zacsweers.metro.compiler.fir.visibility
import dev.zacsweers.metro.compiler.getAndAdd
import dev.zacsweers.metro.compiler.mapNotNullToSet
import dev.zacsweers.metro.compiler.mergeWithNativeContributions
import dev.zacsweers.metro.compiler.removes
import dev.zacsweers.metro.compiler.safePathString
import dev.zacsweers.metro.compiler.tracing.TraceCategories
import dev.zacsweers.metro.compiler.tracing.trace
import org.jetbrains.kotlin.descriptors.Visibilities
import org.jetbrains.kotlin.descriptors.Visibility
import org.jetbrains.kotlin.descriptors.isInterface
import org.jetbrains.kotlin.fir.FirAnnotationContainer
import org.jetbrains.kotlin.fir.FirSession
import org.jetbrains.kotlin.fir.caches.FirCache
import org.jetbrains.kotlin.fir.caches.firCachesFactory
import org.jetbrains.kotlin.fir.declarations.FirClass
import org.jetbrains.kotlin.fir.declarations.FirClassLikeDeclaration
import org.jetbrains.kotlin.fir.declarations.FirRegularClass
import org.jetbrains.kotlin.fir.declarations.utils.classId
import org.jetbrains.kotlin.fir.expressions.FirAnnotation
import org.jetbrains.kotlin.fir.extensions.FirDeclarationPredicateRegistrar
import org.jetbrains.kotlin.fir.extensions.predicateBasedProvider
import org.jetbrains.kotlin.fir.moduleData
import org.jetbrains.kotlin.fir.moduleVisibilityChecker
import org.jetbrains.kotlin.fir.render
import org.jetbrains.kotlin.fir.resolve.getContainingClassSymbol
import org.jetbrains.kotlin.fir.resolve.providers.symbolProvider
import org.jetbrains.kotlin.fir.resolve.toRegularClassSymbol
import org.jetbrains.kotlin.fir.resolve.toSymbol
import org.jetbrains.kotlin.fir.scopes.getSingleClassifier
import org.jetbrains.kotlin.fir.scopes.impl.declaredMemberScope
import org.jetbrains.kotlin.fir.symbols.SymbolInternals
import org.jetbrains.kotlin.fir.symbols.impl.FirClassLikeSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirClassSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirRegularClassSymbol
import org.jetbrains.kotlin.fir.toFirResolvedTypeRef
import org.jetbrains.kotlin.fir.types.ConeKotlinType
import org.jetbrains.kotlin.fir.types.FirResolvedTypeRef
import org.jetbrains.kotlin.fir.types.classId
import org.jetbrains.kotlin.fir.types.coneType
import org.jetbrains.kotlin.fir.types.coneTypeOrNull
import org.jetbrains.kotlin.fir.types.constructClassLikeType
import org.jetbrains.kotlin.name.ClassId
import org.jetbrains.kotlin.name.StandardClassIds
import org.jetbrains.kotlin.platform.isJs
import org.jetbrains.kotlin.platform.isWasm

/**
 * Adds contributed interfaces to the supertypes of `@DependencyGraph` classes. The work happens in
 * [ContributionSupertypes], which [CompositeMetroFirDeclarationGenerationExtension] also uses for
 * graphs from Metro extensions.
 */
internal class ContributedInterfaceSupertypeGenerator(
  private val session: FirSession,
) : FirSupertypeGenerator {
  // Session components become available after Kotlin has created the extensions.
  private val contributions
    get() = session.metroFirBuiltIns.contributionSupertypes

  override fun FirDeclarationPredicateRegistrar.registerPredicates() {
    with(contributions) { registerPredicates() }
  }

  override fun needTransformSupertypes(declaration: FirClassLikeDeclaration): Boolean =
    contributions.needTransformSupertypes(declaration)

  /**
   * FIR doesn't call [computeAdditionalSupertypes] for generated nested `@DependencyGraph` classes.
   * It calls a separate callback for them. Graphs from Metro extensions already got their
   * contributions in [ContributionSupertypes.mergeIntoGeneratedGraph], so only graphs from other
   * plugins need the bridge.
   */
  override fun needsGeneratedClassBridge(klass: FirRegularClass): Boolean {
    return klass.isExtensionGenerated != true && needTransformSupertypes(klass)
  }

  override fun computeAdditionalSupertypes(
    classLikeDeclaration: FirClassLikeDeclaration,
    resolvedSupertypes: List<FirResolvedTypeRef>,
    typeResolver: CompatTypeResolver,
  ): List<ConeKotlinType> {
    return contributions.computeContributionSupertypes(
      classLikeDeclaration,
      typeResolver,
      resolvedSupertypes.map { it.coneType },
    )
  }
}

/** Interop annotations can name a component that determines the contribution scope. */
internal interface FirContributionScopes : FirContributionProvider {
  fun matchesHint(symbol: FirRegularClassSymbol, scope: ClassId): Boolean
}

/**
 * Computes the contributed supertypes of `@DependencyGraph` classes. `MetroFirBuiltIns` holds one
 * instance per session, so every caller shares its contribution caches.
 */
internal class ContributionSupertypes(
  private val session: FirSession,
  private val contributionProviders: List<ContributionProvider>,
) {
  private val typeResolverFactory
    get() = session.metroFirCaches.typeResolverFactory

  // Supertype generation runs before the diagnostic reporter is available.
  private val errors = session.firValues<FirClassLikeSymbol<*>, List<String>>()

  private val pendingBounds = session.firValues<FirClassLikeSymbol<*>, List<ContributedSupertype>>()

  fun errorsFor(symbol: FirClassLikeSymbol<*>): List<String> {
    val messages = errors.getValueIfComputed(symbol).orEmpty()
    val contributions = pendingBounds.getValueIfComputed(symbol) ?: return messages
    return messages + contributions.mapNotNull { it.error(session) }
  }

  private val inCompilationContributingClasses by session.cliCached {
    findInCompilationContributingClasses()
  }

  private fun findInCompilationContributingClasses(): List<FirRegularClassSymbol> {
    val allSessions =
      sequenceOf(session).plus(session.moduleData.allDependsOnDependencies.map { it.session })
    return allSessions
      .flatMap { current ->
        val classes =
          current.predicateBasedProvider.getSymbolsByPredicate(
            current.predicates.contributesAnnotationPredicate,
          )
        classes + current.metroFirCaches.contributingFunctionWrappers()
      }
      .filterIsInstance<FirRegularClassSymbol>()
      .toList()
  }

  private val inCompilationScopesToContributions:
    FirCache<ClassId, Map<ClassId, Boolean>, Nothing?> =
    session.firCachesFactory.createCache { scopeClassId, _ ->
      session.trace(
        name = { "In-compilation contributions for $scopeClassId" },
        category = TraceCategories.FIR_SUPERTYPE,
      ) {
        // The CLI resolves each phase for every file before starting the next one. Plugin
        // annotations are indexed during COMPILER_REQUIRED_ANNOTATIONS, so the index is complete
        // before supertypes resolve and one query can serve every scope. The IDE resolves lazily,
        // so it queries per scope. Generated contributions are resolved separately for each scope.
        val contributingClasses = inCompilationContributingClasses
        val visibleContributingClasses = contributingClasses.filterNot {
          it.visibility(session) == Visibilities.Private
        }
        getScopedContributions(visibleContributingClasses, scopeClassId, fromHints = false)
      }
    }

  private val generatedScopesToContributions: FirCache<ClassId, Map<ClassId, Boolean>, Nothing?> =
    session.firCachesFactory.createCache { scopeClassId, _ ->
      session.trace(
        name = { "Classpath contributions for $scopeClassId" },
        category = TraceCategories.FIR_SUPERTYPE,
      ) {
        val scopeHintFqName = MetroIds.FqNames.scopeHint(scopeClassId)
        val functionsInPackage =
          session.symbolProvider.getTopLevelFunctionSymbols(
            scopeHintFqName.parent(),
            scopeHintFqName.shortName(),
          )

        val filteredFunctions = functionsInPackage.filter {
          when (it.visibility(session)) {
            Visibilities.Internal -> {
              it.moduleData == session.moduleData ||
                @OptIn(SymbolInternals::class)
                session.moduleVisibilityChecker?.isInFriendModule(it.fir) == true
            }
            else -> true
          }
        }

        val contributingClasses = filteredFunctions.mapNotNull { contribution ->
          // This is the single value param
          contribution.valueParameterSymbols
            .single()
            .resolvedReturnType
            .toRegularClassSymbol(session)
        }

        session.metroFirBuiltIns.writeDiagnostic(
          "discovered-hints-fir",
          { "${scopeClassId.safePathString}.txt" },
        ) {
          val allFunctions =
            functionsInPackage
              .map { @OptIn(SymbolInternals::class) it.fir.render() }
              .sorted()
              .joinToString("\n")

          val filtered =
            filteredFunctions
              .map { @OptIn(SymbolInternals::class) it.fir.render() }
              .sorted()
              .joinToString("\n")

          val contributedIds =
            contributingClasses.map { it.classId.safePathString }.sorted().joinToString("\n")

          buildString {
            appendLine("== All functions")
            appendLine(allFunctions)
            appendLine()
            appendLine("== Filtered functions")
            appendLine(filtered)
            appendLine()
            appendLine("== Contributing classes")
            appendLine(contributedIds)
          }
        }

        getScopedContributions(contributingClasses, scopeClassId, fromHints = true)
      }
    }

  /**
   * @param contributingClasses The classes annotated with some number of @ContributesX annotations.
   * @return Contributions matching [scopeClassId], with `true` for binding containers.
   *   Contributions from other scopes are omitted.
   */
  private fun getScopedContributions(
    contributingClasses: List<FirRegularClassSymbol>,
    scopeClassId: ClassId,
    fromHints: Boolean,
  ): Map<ClassId, Boolean> {
    return buildMap {
      for (originClass in contributingClasses) {
        if (originClass.isBindingContainer(session)) {
          // Another graph scope mustn't change a matching container's classification.
          if (containerMatchesScope(originClass, scopeClassId)) {
            put(originClass.classId, true)
          }
          continue
        }

        val generateClassesInIr = session.metroFirBuiltIns.options.generateClassesInIr
        if (generateClassesInIr || originClass.injectedFunctionSource != null) {
          // In IR-only mode MetroContribution marker classes are not generated in FIR. Keep only
          // source interfaces that directly contribute a user-visible supertype. Binding-like
          // contributions are still tracked for replacement logic, but filtered out when
          // building supertypes.
          val contributesDirectly = originClass.directlyContributesTo(scopeClassId, fromHints)
          if (contributesDirectly) {
            put(originClass.classId, false)
          } else if (originClass.bindingLikeContributionMatchesScope(scopeClassId)) {
            put(originClass.classId, true)
          }
          continue
        }

        val classDeclarationContainer =
          originClass.declaredMemberScope(session, memberRequiredPhase = null)

        val contributionNames =
          classDeclarationContainer.getClassifierNames().filter {
            it.identifier.startsWith(MetroIds.Names.MetroContributionNamePrefix.identifier)
          }

        for (nestedClassName in contributionNames) {
          val nestedClass =
            classDeclarationContainer.getSingleClassifier(nestedClassName) ?: continue
          @OptIn(SymbolInternals::class)
          val markerScope = (nestedClass as? FirClassSymbol<*>)?.fir?.contributionTarget?.scope
          val scopeId =
            markerScope
              ?: nestedClass
                .annotationsIn(session, setOf(MetroIds.ClassIds.metroContribution))
                .single()
                .resolvedScopeClassId(session, typeResolverFactory.create(originClass))

          if (scopeId == scopeClassId) {
            val nestedClassSymbol = nestedClass.expectAsOrNull<FirClassLikeSymbol<*>>()
            val isBindingContainer = nestedClassSymbol?.isBindingContainer(session) == true
            put(originClass.classId.createNestedClassId(nestedClassName), isBindingContainer)
          }
        }
      }
    }
  }

  private fun FirRegularClassSymbol.directlyContributesTo(
    scopeClassId: ClassId,
    fromHints: Boolean,
  ): Boolean {
    if (!classKind.isInterface) {
      return false
    }

    if (contributionProviders.isNotEmpty() && matchesExtensionHint(scopeClassId, fromHints)) {
      return true
    }

    return annotationsIn(session, session.classIds.contributesToAnnotations).any {
      it.resolvedScopeClassId(session, typeResolverFactory.create(this)) == scopeClassId
    }
  }

  private fun FirRegularClassSymbol.matchesExtensionHint(
    scopeClassId: ClassId,
    fromHints: Boolean,
  ): Boolean {
    val hint = ContributionHint(classId, scopeClassId)
    for (provider in contributionProviders) {
      val isSupertype = provider.isHintedSupertype(hint) { annotationsIn(session, setOf(it)).any() }
      if (!isSupertype) {
        continue
      }

      // Interop providers can also check a source declaration against its component.
      val matches =
        if (provider is FirContributionScopes) {
          provider.matchesHint(this, scopeClassId)
        } else {
          fromHints
        }

      if (matches) {
        return true
      }
    }

    return false
  }

  private fun FirRegularClassSymbol.bindingLikeContributionMatchesScope(
    scopeClassId: ClassId,
  ): Boolean {
    return annotationsIn(session, session.classIds.contributesBindingLikeAnnotationsWithContainers)
      .any { it.resolvedScopeClassId(session, contributionResolver(session)) == scopeClassId }
  }

  /**
   * A container can declare its scope with `@ContributesTo` or with an annotation understood by an
   * extension. Hilt, for example, maps the component named by `@InstallIn` to a scope.
   */
  private fun containerMatchesScope(
    container: FirRegularClassSymbol,
    scopeClassId: ClassId,
  ): Boolean {
    val matchesContributesTo =
      container.annotationsIn(session, session.classIds.contributesToAnnotations).any {
        it.resolvedScopeClassId(session, typeResolverFactory.create(container)) == scopeClassId
      }
    return matchesContributesTo ||
      contributionProviders.any {
        it is FirContributionScopes && it.matchesHint(container, scopeClassId)
      }
  }

  private fun FirAnnotationContainer.graphAnnotation(): FirAnnotation? {
    return annotations
      .annotationsIn(session, session.classIds.dependencyGraphAnnotations)
      .firstOrNull()
  }

  fun needTransformSupertypes(declaration: FirClassLikeDeclaration): Boolean {
    // Note: we check the annotation directly rather than using the predicate-based provider
    // because generated @DependencyGraph classes (from external FIR extensions) are not
    // visible to the predicate-based provider.
    val graphAnnotation = declaration.graphAnnotation() ?: return false

    // @MergeContributionsInIr opts the graph out of FIR-side merging entirely.
    if (declaration.isAnnotatedWithAny(session, setOf(MetroIds.ClassIds.mergeContributionsInIr))) {
      return false
    }

    // Can't check the scope class ID here but we'll check in computeAdditionalSupertypes
    return graphAnnotation.scopeArgument(session) != null
  }

  fun FirDeclarationPredicateRegistrar.registerPredicates() {
    with(session.predicates) {
      register(
        dependencyGraphPredicate,
        contributesAnnotationPredicate,
        functionContributionPredicate,
        graphExtensionFactoryPredicate,
        qualifiersPredicate,
        bindingContainerPredicate,
        originPredicate,
        mergeContributionsInIrPredicate,
      )
    }
    // Register predicates from external contribution extensions
    for (extension in contributionProviders) {
      if (extension is FirContributionProvider) {
        with(extension) { registerPredicates() }
      }
    }
  }

  /**
   * Adds contributed supertypes to a `@DependencyGraph` class that a Metro extension generated.
   * This drops the default `Any` supertype when it adds others. Kotlin does the same for generated
   * nested classes.
   */
  fun mergeIntoGeneratedGraph(klass: FirClass) {
    if (!needTransformSupertypes(klass)) {
      return
    }

    val existing = klass.superTypeRefs
    val additions =
      computeContributionSupertypes(
        klass,
        null,
        existing.mapNotNull { it.coneTypeOrNull },
      )
    if (additions.isEmpty()) {
      return
    }

    val explicit = existing.filterNot { it.coneTypeOrNull?.classId == StandardClassIds.Any }
    klass.replaceSuperTypeRefs(explicit + additions.map { it.toFirResolvedTypeRef() })
  }

  private fun FirClassSymbol<*>.originClassIdChain(): List<ClassId> {
    return computeOriginClassIdChain(
      startClass = this,
      originClassId = { currentClass ->
        typeResolverFactory.create(currentClass)?.let { currentTypeResolver ->
          currentClass.originClassId(session, currentTypeResolver)
        }
      },
      resolveClass = { originClassId ->
        originClassId.toSymbol(session)?.expectAsOrNull<FirClassSymbol<*>>()
      },
    )
  }

  private fun MutableSet<ClassId>.addReplacements(
    source: FirClassSymbol<*>,
    scopes: Set<ClassId>,
  ) {
    val resolver = source.contributionResolver(session) ?: return
    val annotations =
      source.annotationsIn(session, session.classIds.allContributesAnnotationsWithContainers)

    for (annotation in annotations) {
      if (annotation.resolvedScopeClassId(session, resolver) in scopes) {
        addAll(annotation.resolvedReplacedClassIds(session, resolver))
      }
    }
  }

  fun computeContributionSupertypes(
    classLikeDeclaration: FirClassLikeDeclaration,
    ownerResolver: CompatTypeResolver?,
    existingSupertypes: List<ConeKotlinType>,
  ): List<ConeKotlinType> {
    val existingSupertypeClassIds = existingSupertypes.mapNotNullToSet { it.classId }
    val graphAnnotation = classLikeDeclaration.graphAnnotation() ?: return emptyList()

    val typeResolver = typeResolverFactory.forOwner(classLikeDeclaration.symbol, ownerResolver)
    val scopes = buildSet {
      graphAnnotation.resolvedScopeClassId(session, typeResolver)?.let(::add)
      graphAnnotation.resolvedAdditionalScopesClassIds(session, typeResolver).let(::addAll)
    }
      .filterNotTo(mutableSetOf()) { it == StandardClassIds.Nothing }

    for (classId in scopes) {
      session.trackFqNameLookup(MetroIds.FqNames.scopeHint(classId), classLikeDeclaration.source)
      for (extension in contributionProviders) {
        for (fqName in extension.lookupFqNames(classId)) {
          session.trackFqNameLookup(fqName, classLikeDeclaration.source)
        }
      }
    }

    // Cache lambdas trace themselves on miss; cache hits don't open spans.
    val contributionMappingsByClassId =
      mutableMapOf<ClassId, Boolean>().apply {
        for (scopeClassId in scopes) {
          val classPathContributions = generatedScopesToContributions.getValue(scopeClassId, null)
          val inCompilationContributions =
            inCompilationScopesToContributions.getValue(scopeClassId, null)
          for ([classId, isBindingContainer] in
            (inCompilationContributions + classPathContributions)) {
            put(classId, isBindingContainer)
          }
        }
      }

    val generateClassesInIr = session.metroFirBuiltIns.options.generateClassesInIr

    // Only generated interface markers stand in for their parent. A binding container has its
    // own identity even when it's nested inside another class.
    fun contributionId(classId: ClassId, isBindingContainer: Boolean): ClassId? {
      return if (generateClassesInIr || isBindingContainer) {
        classId
      } else {
        classId.outerClassId
      }
    }

    val contributions =
      HashMap<ClassId, ConeKotlinType>(calculateInitialCapacity(contributionMappingsByClassId.size))
    for ([classId, isBindingContainer] in contributionMappingsByClassId) {
      val id = contributionId(classId, isBindingContainer) ?: continue
      contributions[id] = classId.constructClassLikeType(emptyArray())
    }

    val externalContributions =
      contributionProviders.contributionsFor(scopes, classLikeDeclaration.classId)
    val presentIds =
      if (externalContributions.isEmpty()) {
        contributions.keys
      } else {
        contributions.keys + externalContributions.map { it.originClassId }
      }

    val excluded = graphAnnotation.resolvedExcludedClassIds(session, typeResolver)
    if (presentIds.isEmpty() && excluded.isEmpty()) {
      return emptyList()
    }

    val originToContributions = mutableMapOf<ClassId, MutableSet<ClassId>>()
    val containerOrigins = mutableMapOf<ClassId, ClassId>()
    val nestedFactories = mutableMapOf<ClassId, MutableSet<ClassId>>()

    session.trace({ "Build origin map" }, category = TraceCategories.FIR_SUPERTYPE) {
      for (id in presentIds) {
        val symbol = id.toSymbol(session)?.expectAsOrNull<FirRegularClassSymbol>() ?: continue
        val origins = symbol.originClassIdChain()
        for (origin in origins) {
          originToContributions.getAndAdd(origin, id)
        }

        if (contributionMappingsByClassId[id] == true) {
          origins.firstOrNull()?.let { containerOrigins[id] = it }
        }

        // Check the factory because FIR may not have resolved @GraphExtension on its parent yet.
        if (excluded.isNotEmpty()) {
          val parent = id.outerClassId ?: continue
          if (parent !in excluded) {
            continue
          }

          if (
            symbol.isAnnotatedWithAny(session, session.classIds.graphExtensionFactoryAnnotations)
          ) {
            nestedFactories.getAndAdd(parent, id)
          }
        }
      }
    }

    val plan =
      session.trace(
        { "Process exclusions and replacements" },
        category = TraceCategories.FIR_SUPERTYPE,
      ) {
        externalContributions.mergeWithNativeContributions(
          presentIds = presentIds,
          excluded = excluded,
          originToIds = originToContributions,
          nestedChildrenOf = { nestedFactories[it].orEmpty() },
          replacementsFrom = { survivors ->
            buildSet {
              for ([classId, isBindingContainer] in contributionMappingsByClassId) {
                val id = contributionId(classId, isBindingContainer) ?: continue
                if (id !in survivors) {
                  continue
                }

                val source = id.toSymbol(session)?.expectAsOrNull<FirClassSymbol<*>>() ?: continue
                addReplacements(source, scopes)
              }

              // Generated provider containers carry only @Origin. Their source declares the
              // scoped @ContributesBinding replacements and can be absent from the graph itself.
              for ([containerId, originId] in containerOrigins) {
                if (containerId !in survivors) {
                  continue
                }

                if (originId in contributions && originId !in survivors) {
                  continue
                }

                val origin =
                  originId.toSymbol(session)?.expectAsOrNull<FirClassSymbol<*>>() ?: continue
                addReplacements(origin, scopes)
              }
            }
          },
        )
      }

    contributions.keys.removeAll(plan.removed)

    if (plan.unmatchedExclusions.isNotEmpty()) {
      session.metroFirBuiltIns.writeDiagnostic(
        "merging-unmatched-exclusions-fir",
        { "${classLikeDeclaration.classId.safePathString}.txt" },
      ) {
        plan.unmatchedExclusions.map { it.safePathString }.sorted().joinToString("\n")
      }
    }

    if (plan.unmatchedReplacements.isNotEmpty()) {
      session.metroFirBuiltIns.writeDiagnostic(
        "merging-unmatched-replacements-fir",
        { "${classLikeDeclaration.classId.safePathString}.txt" },
      ) {
        plan.unmatchedReplacements.map { it.safePathString }.sorted().joinToString("\n")
      }
    }

    val declarationClassId = classLikeDeclaration.classId
    // Used to avoid promoting parents whose visibility is narrower than the graph. The generated
    // MetroContributionTo<Scope> intermediate is @Deprecated(HIDDEN) so it's invisible to
    // Kotlin's exposure check; MergedContributionChecker reports the Metro-specific error. But
    // promoting the parent directly would additionally trigger the builtin exposure diagnostic.
    // Effective visibility isn't resolved yet at supertype generation, so use raw visibility.
    val declarationVisibility = (classLikeDeclaration as? FirClass)?.visibility

    val externalSupertypes = buildList {
      if (externalContributions.isEmpty()) {
        return@buildList
      }

      val messages = mutableListOf<String>()
      val resolver = FirExtensionContributions(session, classLikeDeclaration.symbol, messages::add)
      for (existing in existingSupertypes) {
        existing.classId?.let { resolver.add(it, existing, declarationClassId) }
      }

      val typed = mutableListOf<ContributedSupertype>()
      for (external in externalContributions) {
        if (plan.removes(external) || external is GraphContribution.BindingContainer) {
          continue
        }

        val type = resolver.resolve(external) ?: continue
        if (resolver.add(external.classId, type, external.originClassId)) {
          add(type)
          if (external is GraphContribution.Supertype && external.typeArguments.isNotEmpty()) {
            typed += ContributedSupertype(external, type)
          }
        }
      }

      if (messages.isNotEmpty()) {
        errors.getValue(classLikeDeclaration.symbol, messages)
      }

      if (typed.isNotEmpty()) {
        pendingBounds.getValue(classLikeDeclaration.symbol, typed)
      }
    }

    return session.trace({ "Build supertypes" }, category = TraceCategories.FIR_SUPERTYPE) {
      contributions
        .flatMap { [parentClassId, metroContribution] ->
          // Filter out binding containers and self-references — they participate in replacements
          // but not in supertypes
          if (
            metroContribution.classId?.outerClassId?.outerClassId == declarationClassId ||
              contributionMappingsByClassId[metroContribution.classId] == true
          ) {
            return@flatMap emptyList()
          }

          if (generateClassesInIr) {
            val contributionClassId = metroContribution.classId ?: return@flatMap emptyList()
            if (contributionClassId in existingSupertypeClassIds) {
              return@flatMap emptyList()
            }

            // Hidden MetroContributionTo<Scope> markers are generated in IR only, so FIR must not
            // reference them as supertypes before their class shells exist.
            val contributionSymbol = contributionClassId.toSymbol(session)
            val isContributedInterface =
              contributionSymbol is FirRegularClassSymbol &&
                contributionSymbol.classKind.isInterface
            if (!isContributedInterface) {
              return@flatMap emptyList()
            }

            // The original @ContributesTo interface is user-authored and visible in FIR. Keep that
            // direct supertype so graph extension relationships remain visible in the IDE.
            return@flatMap listOf(metroContribution)
          }

          // For @ContributesTo interfaces, also emit the parent contributing interface directly
          // alongside the generated MetroContributionTo<Scope> intermediate. Kotlin/Native's
          // Objective-C framework exporter hides the @Deprecated(HIDDEN) intermediates and does
          // not transitively hoist their non-hidden supertypes into the child class's
          // superprotocol list, so the parent has to be a direct supertype to appear in
          // Swift/ObjC framework headers. Graph extension factories are normally excluded, but
          // JS/Wasm KLIB metadata also needs the direct factory supertype for downstream source
          // calls to resolve.
          // https://github.com/ZacSweers/metro/issues/2185
          val parentSymbol =
            parentClassId.toSymbol(session)?.expectAsOrNull<FirRegularClassSymbol>()
              ?: return@flatMap listOf(metroContribution)

          val contributesToThisScope =
            parentSymbol.annotationsIn(session, session.classIds.contributesToAnnotations).any {
              it.resolvedScopeClassId(session, typeResolverFactory.create(parentSymbol)) in scopes
            }

          if (!contributesToThisScope) return@flatMap listOf(metroContribution)

          val isGraphExtensionFactory =
            parentSymbol.isAnnotatedWithAny(
              session,
              session.classIds.graphExtensionFactoryAnnotations,
            )

          val promoteGraphExtensionFactory =
            isGraphExtensionFactory &&
              (session.moduleData.platform.isJs() || session.moduleData.platform.isWasm())

          val promoteParent =
            parentSymbol.classKind.isInterface &&
              parentClassId !in existingSupertypeClassIds &&
              (!isGraphExtensionFactory || promoteGraphExtensionFactory) &&
              (declarationVisibility == null ||
                !parentSymbol.exposesNarrowerVisibilityThan(declarationVisibility))

          if (promoteParent) {
            listOf(metroContribution, parentClassId.constructClassLikeType(emptyArray()))
          } else {
            listOf(metroContribution)
          }
        }
        .plus(externalSupertypes)
        // A dependency hint and a plugin can name the same interface.
        .filterNot { it.classId in existingSupertypeClassIds }
        .distinct()
        .sortedBy { it.classId?.asString() }
    }
  }

  /**
   * Walks this symbol and its containing-class chain and returns the narrowest raw visibility. Used
   * as a coarse stand-in for `effectiveVisibility`, which is not yet resolved during supertype
   * generation.
   */
  private fun FirClassLikeSymbol<*>.narrowestContainerVisibility(): Visibility {
    var narrowest: Visibility = visibility(session)
    var current: FirClassLikeSymbol<*>? = getContainingClassSymbol()
    while (current != null) {
      val v = current.visibility(session)
      if ((Visibilities.compare(v, narrowest) ?: 0) < 0) narrowest = v
      current = current.getContainingClassSymbol()
    }
    return narrowest
  }

  /**
   * Returns true if adding this symbol as a supertype of a declaration with [declarationVisibility]
   * would trigger Kotlin's builtin exposure diagnostic.
   */
  private fun FirClassLikeSymbol<*>.exposesNarrowerVisibilityThan(
    declarationVisibility: Visibility,
  ): Boolean {
    return (Visibilities.compare(declarationVisibility, narrowestContainerVisibility()) ?: 0) > 0
  }
}
