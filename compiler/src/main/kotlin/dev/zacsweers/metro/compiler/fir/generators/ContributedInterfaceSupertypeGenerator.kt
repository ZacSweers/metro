// Copyright (C) 2025 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.fir.generators

import dev.zacsweers.metro.compiler.MetroOptions
import dev.zacsweers.metro.compiler.api.fir.MetroContributionExtension
import dev.zacsweers.metro.compiler.calculateInitialCapacity
import dev.zacsweers.metro.compiler.compat.CompatContext
import dev.zacsweers.metro.compiler.compat.CompatTypeResolver
import dev.zacsweers.metro.compiler.compat.FirSupertypeGenerator
import dev.zacsweers.metro.compiler.computeOriginClassIdChain
import dev.zacsweers.metro.compiler.expectAs
import dev.zacsweers.metro.compiler.expectAsOrNull
import dev.zacsweers.metro.compiler.fir.annotationsIn
import dev.zacsweers.metro.compiler.fir.caching
import dev.zacsweers.metro.compiler.fir.classIds
import dev.zacsweers.metro.compiler.fir.compatContext
import dev.zacsweers.metro.compiler.fir.forOwner
import dev.zacsweers.metro.compiler.fir.isAnnotatedWithAny
import dev.zacsweers.metro.compiler.fir.isBindingContainer
import dev.zacsweers.metro.compiler.fir.isCli
import dev.zacsweers.metro.compiler.fir.isExtensionGenerated
import dev.zacsweers.metro.compiler.fir.metroFirBuiltIns
import dev.zacsweers.metro.compiler.fir.originClassId
import dev.zacsweers.metro.compiler.fir.predicates
import dev.zacsweers.metro.compiler.fir.resolvedAdditionalScopesClassIds
import dev.zacsweers.metro.compiler.fir.resolvedExcludedClassIds
import dev.zacsweers.metro.compiler.fir.resolvedReplacedClassIds
import dev.zacsweers.metro.compiler.fir.resolvedScopeClassId
import dev.zacsweers.metro.compiler.fir.scopeArgument
import dev.zacsweers.metro.compiler.fir.trackFqNameLookup
import dev.zacsweers.metro.compiler.getAndAdd
import dev.zacsweers.metro.compiler.hilt.HiltComponentScopeMapping
import dev.zacsweers.metro.compiler.hilt.HiltSymbols
import dev.zacsweers.metro.compiler.mapNotNullToSet
import dev.zacsweers.metro.compiler.safePathString
import dev.zacsweers.metro.compiler.symbols.Symbols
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
import org.jetbrains.kotlin.fir.declarations.utils.visibility
import org.jetbrains.kotlin.fir.expressions.FirAnnotation
import org.jetbrains.kotlin.fir.extensions.FirDeclarationPredicateRegistrar
import org.jetbrains.kotlin.fir.extensions.predicateBasedProvider
import org.jetbrains.kotlin.fir.moduleData
import org.jetbrains.kotlin.fir.moduleVisibilityChecker
import org.jetbrains.kotlin.fir.render
import org.jetbrains.kotlin.fir.resolve.getContainingClassSymbol
import org.jetbrains.kotlin.fir.resolve.providers.symbolProvider
import org.jetbrains.kotlin.fir.resolve.toClassSymbol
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
      resolvedSupertypes.mapNotNullToSet { it.coneType.classId },
    )
  }
}

/**
 * Computes the contributed supertypes of `@DependencyGraph` classes. `MetroFirBuiltIns` holds one
 * instance per session, so every caller shares its contribution caches.
 */
internal class ContributionSupertypes(
  private val session: FirSession,
  private val loadExternalContributionExtensions:
    (FirSession, MetroOptions, CompatContext) -> List<MetroContributionExtension>,
) {

  /** External contribution extensions loaded via ServiceLoader. */
  private val externalContributionExtensions: List<MetroContributionExtension> by lazy {
    val options = session.metroFirBuiltIns.options
    loadExternalContributionExtensions(session, options, session.compatContext)
  }

  private val typeResolverFactory by lazy {
    session.metroFirBuiltIns.contributionResolverFactory.caching()
  }

  /**
   * Lazy component-to-scope mapping for Hilt interop. Null when interop is disabled so we skip the
   * `@InstallIn` lookup entirely on the hot path. Owns this generator's single-pass in-round scan.
   */
  private val hiltComponentScopes: HiltComponentScopeMapping? by lazy {
    if (session.metroFirBuiltIns.options.enableHiltInterop) {
      HiltComponentScopeMapping(session)
    } else {
      null
    }
  }

  private val inCompilationContributingClasses:
    FirCache<Unit, List<FirRegularClassSymbol>, Nothing?> =
    session.firCachesFactory.createCache { _, _ -> findInCompilationContributingClasses() }

  private fun findInCompilationContributingClasses(): List<FirRegularClassSymbol> {
    val allSessions =
      sequenceOf(session).plus(session.moduleData.allDependsOnDependencies.map { it.session })
    return allSessions
      .flatMap {
        it.predicateBasedProvider.getSymbolsByPredicate(
          it.predicates.contributesAnnotationPredicate,
        )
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
        val contributingClasses =
          if (session.isCli()) {
            inCompilationContributingClasses.getValue(Unit, null)
          } else {
            findInCompilationContributingClasses()
          }
        val visibleContributingClasses = contributingClasses.filterNot {
          it.visibility == Visibilities.Private
        }
        getScopedContributions(visibleContributingClasses, scopeClassId)
      }
    }

  private val generatedScopesToContributions: FirCache<ClassId, Map<ClassId, Boolean>, Nothing?> =
    session.firCachesFactory.createCache { scopeClassId, _ ->
      session.trace(
        name = { "Classpath contributions for $scopeClassId" },
        category = TraceCategories.FIR_SUPERTYPE,
      ) {
        val scopeHintFqName = Symbols.FqNames.scopeHint(scopeClassId)
        val functionsInPackage =
          session.symbolProvider.getTopLevelFunctionSymbols(
            scopeHintFqName.parent(),
            scopeHintFqName.shortName(),
          )

        val filteredFunctions = functionsInPackage.filter {
          when (it.visibility) {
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

        getScopedContributions(contributingClasses, scopeClassId)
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
        if (generateClassesInIr) {
          // In IR-only mode MetroContribution marker classes are not generated in FIR. Keep only
          // source interfaces that directly contribute a user-visible supertype. Binding-like
          // contributions are still tracked for replacement logic, but filtered out when
          // building supertypes.
          val contributesDirectly = originClass.directlyContributesTo(scopeClassId)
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
            it.identifier.startsWith(Symbols.Names.MetroContributionNamePrefix.identifier)
          }

        for (nestedClassName in contributionNames) {
          val nestedClass = classDeclarationContainer.getSingleClassifier(nestedClassName)

          val scopeId =
            nestedClass
              ?.annotationsIn(session, setOf(Symbols.ClassIds.metroContribution))
              ?.single()
              ?.resolvedScopeClassId(session, typeResolverFactory.create(originClass))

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
  ): Boolean {
    if (!classKind.isInterface) {
      return false
    }
    val isHiltEntryPoint =
      hiltComponentScopes != null && annotationsIn(session, setOf(HiltSymbols.EntryPoint)).any()
    if (isHiltEntryPoint) {
      return containerMatchesScope(this, scopeClassId)
    }
    return annotationsIn(session, session.classIds.contributesToAnnotations).any {
      it.resolvedScopeClassId(session, typeResolverFactory.create(this)) == scopeClassId
    }
  }

  private fun FirRegularClassSymbol.bindingLikeContributionMatchesScope(
    scopeClassId: ClassId,
  ): Boolean {
    return annotationsIn(session, session.classIds.contributesBindingLikeAnnotationsWithContainers)
      .any { it.resolvedScopeClassId(session, typeResolverFactory.create(this)) == scopeClassId }
  }

  /**
   * Whether [container] is declared to be in-scope for [scopeClassId], via either
   * `@ContributesTo(scope = scopeClassId)` or a Hilt `@InstallIn(component)` whose `component` maps
   * to `scopeClassId`. Both shapes drive the supertype loop's binding-container filter.
   */
  private fun containerMatchesScope(
    container: FirRegularClassSymbol,
    scopeClassId: ClassId,
  ): Boolean {
    val matchesContributesTo =
      container.annotationsIn(session, session.classIds.contributesToAnnotations).any {
        it.resolvedScopeClassId(session, typeResolverFactory.create(container)) == scopeClassId
      }
    if (matchesContributesTo) return true
    val hiltScopes = hiltComponentScopes ?: return false
    return hiltScopes.installInComponents(container, typeResolverFactory.create(container)).any {
      hiltScopes.resolveScope(it) == scopeClassId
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
    if (declaration.isAnnotatedWithAny(session, setOf(Symbols.ClassIds.mergeContributionsInIr))) {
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
        graphExtensionFactoryPredicate,
        qualifiersPredicate,
        bindingContainerPredicate,
        originPredicate,
        mergeContributionsInIrPredicate,
      )
    }
    // Register predicates from external contribution extensions
    for (extension in externalContributionExtensions) {
      with(extension) { registerPredicates() }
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
        existing.mapNotNullToSet { it.coneTypeOrNull?.classId },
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

  fun computeContributionSupertypes(
    classLikeDeclaration: FirClassLikeDeclaration,
    ownerResolver: CompatTypeResolver?,
    existingSupertypeClassIds: Set<ClassId>,
  ): List<ConeKotlinType> {
    val graphAnnotation = classLikeDeclaration.graphAnnotation() ?: return emptyList()

    val typeResolver = typeResolverFactory.forOwner(classLikeDeclaration.symbol, ownerResolver)
    val scopes = buildSet {
      graphAnnotation.resolvedScopeClassId(session, typeResolver)?.let(::add)
      graphAnnotation.resolvedAdditionalScopesClassIds(session, typeResolver).let(::addAll)
    }
      .filterNotTo(mutableSetOf()) { it == StandardClassIds.Nothing }

    for (classId in scopes) {
      session.trackFqNameLookup(Symbols.FqNames.scopeHint(classId), classLikeDeclaration.source)
      for (extension in externalContributionExtensions) {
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
          for ((classId, isBindingContainer) in
            (inCompilationContributions + classPathContributions)) {
            put(classId, isBindingContainer)
          }
        }
      }

    val generateClassesInIr = session.metroFirBuiltIns.options.generateClassesInIr

    val contributionClassLikes =
      contributionMappingsByClassId.keys.map { classId ->
        classId.constructClassLikeType(emptyArray())
      }

    val contributions =
      HashMap<ClassId, ConeKotlinType>(calculateInitialCapacity(contributionClassLikes.size))
        .apply {
          for (contribution in contributionClassLikes) {
            val contributionClassId = contribution.expectAs<ConeKotlinType>().classId ?: continue
            val classId =
              if (generateClassesInIr) {
                // FIR only sees the original @ContributesTo interface in this mode.
                contributionClassId
              } else {
                // This is always the `MetroContribution`, the contribution is its parent
                contributionClassId.outerClassId ?: continue
              }
            put(classId, contribution)
          }
        }

    // Gather contributions from external extensions
    // These provide supertypes directly along with replacement/origin metadata
    val externalContributions = mutableListOf<MetroContributionExtension.Contribution>()
    for (scopeClassId in scopes) {
      for (extension in externalContributionExtensions) {
        externalContributions.addAll(extension.getContributions(scopeClassId, typeResolverFactory))
      }
    }

    // Track which external contributions replace which classes
    val externalReplacements = mutableMapOf<ClassId, MutableSet<ClassId>>()

    // Add external contributions to the contributions map
    for (externalContribution in externalContributions) {
      externalContribution.supertype.classId ?: continue

      // Use the origin as the key (similar to how native contributions use parentClassId)
      contributions[externalContribution.originClassId] = externalContribution.supertype

      // Track replacements from external contributions
      for (replacedClassId in externalContribution.replaces) {
        externalReplacements
          .getOrPut(replacedClassId) { mutableSetOf() }
          .add(externalContribution.originClassId)
      }
    }

    val excluded = graphAnnotation.resolvedExcludedClassIds(session, typeResolver)
    if (contributions.isEmpty() && excluded.isEmpty() && externalContributions.isEmpty()) {
      return emptyList()
    }

    // Containers and origin targets can lack their own supertype entry. Track their removal too
    // so they don't supply replacements after an exclusion.
    val removedContributionClassIds = mutableSetOf<ClassId>()

    fun removeContribution(classId: ClassId, unmatched: MutableSet<ClassId>) {
      removedContributionClassIds += classId
      val removed = contributions.remove(classId)
      if (removed == null) {
        unmatched += classId
      }
    }

    // Build a cache of origin class -> contribution classes mappings upfront
    // This maps from an origin class to all contributions that have @Origin pointing to it
    // TODO make this lazily computed?
    val originToContributions = mutableMapOf<ClassId, MutableSet<ClassId>>()

    session.trace({ "Build origin map" }, category = TraceCategories.FIR_SUPERTYPE) {
      // Check regular contributions (classes with nested `MetroContribution`)
      for ((parentClassId, _) in contributions) {
        val parentSymbol =
          parentClassId.toSymbol(session)?.expectAsOrNull<FirRegularClassSymbol>() ?: continue
        for (originClassId in parentSymbol.originClassIdChain()) {
          originToContributions.getAndAdd(originClassId, parentClassId)
        }
      }

      // Also check binding containers (e.g., @ContributesTo classes)
      for ((containerClassId, isBindingContainer) in contributionMappingsByClassId) {
        if (!isBindingContainer) continue
        val containerSymbol =
          containerClassId.toSymbol(session)?.expectAsOrNull<FirRegularClassSymbol>() ?: continue
        for (originClassId in containerSymbol.originClassIdChain()) {
          originToContributions.getAndAdd(originClassId, containerClassId)
        }
      }

      // Add external contributions' origins to the mapping
      // External contributions provide their origin directly in the Contribution data class
      for (externalContribution in externalContributions) {
        // The origin maps to itself for external contributions (they are self-referential)
        originToContributions
          .getOrPut(externalContribution.originClassId) { mutableSetOf() }
          .add(externalContribution.originClassId)
      }
    }

    val unmatchedExclusions = mutableSetOf<ClassId>()

    if (excluded.isNotEmpty()) {
      session.trace({ "Process exclusions" }, category = TraceCategories.FIR_SUPERTYPE) {
        for (excludedClassId in excluded) {
          removeContribution(excludedClassId, unmatchedExclusions)

          // If the target is a binding container, remove it from our mappings
          contributionMappingsByClassId[excludedClassId]
            ?.takeIf { it }
            ?.let { contributionMappingsByClassId.remove(excludedClassId) }

          // Remove contributions that have @Origin annotation pointing to the excluded class
          originToContributions[excludedClassId]?.forEach { contributionId ->
            removeContribution(contributionId, unmatchedExclusions)
          }

          // If the target is `@GraphExtension`, also implicitly exclude its nested factory if
          // available
          // TODO this is finicky and the target class's annotations aren't resolved.
          //  Ideally we also && targetClass.isAnnotatedWithAny(session,
          //  session.classIds.graphExtensionAnnotations)
          val targetClass =
            excludedClassId.toSymbol(session)?.expectAsOrNull<FirRegularClassSymbol>()
          if (targetClass != null) {
            for (nestedClassName in
              targetClass.declaredMemberScope(session, null).getClassifierNames()) {
              val nestedClassId = excludedClassId.createNestedClassId(nestedClassName)
              if (nestedClassId in contributions) {
                nestedClassId.toSymbol(session)?.expectAsOrNull<FirRegularClassSymbol>()?.let {
                  if (
                    it.isAnnotatedWithAny(
                      session,
                      session.classIds.graphExtensionFactoryAnnotations,
                    )
                  ) {
                    // Exclude its factory class too
                    removeContribution(nestedClassId, unmatchedExclusions)
                  }
                }
              }
            }
          }
        }
      }
    }

    if (unmatchedExclusions.isNotEmpty()) {
      session.metroFirBuiltIns.writeDiagnostic(
        "merging-unmatched-exclusions-fir",
        { "${classLikeDeclaration.classId.safePathString}.txt" },
      ) {
        unmatchedExclusions.map { it.safePathString }.sorted().joinToString("\n")
      }
    }

    // Process replacements from native contributions
    val unmatchedReplacements = mutableSetOf<ClassId>()

    session.trace({ "Process replacements" }, category = TraceCategories.FIR_SUPERTYPE) {
      // Collect every replacement before removing anything. Replacements from contributions
      // that survived exclusions still apply when another contribution replaces them.
      val survivingExternalOrigins = contributions.keys.toSet()
      val replacedClassIds =
        contributionClassLikes
          .mapNotNull {
            val contributionClassId = it.expectAs<ConeKotlinType>().classId
            if (contributionClassId in removedContributionClassIds) {
              return@mapNotNull null
            }
            val symbol = it.toClassSymbol(session)
            if (contributionMappingsByClassId[contributionClassId] == true) {
              // It's a binding container, use as-is
              symbol
            } else if (generateClassesInIr) {
              // IR-only mode tracks direct source interfaces, not nested MetroContribution markers.
              symbol
            } else {
              // It's a contribution, get its original parent
              symbol?.getContainingClassSymbol()
            }
          }
          .filterNot { it.classId in removedContributionClassIds }
          .plus(
            // When generateContributionProviders is enabled, binding contributions are represented
            // by provider-holder binding containers that only carry @Origin. Scan the origin class
            // too so its original @ContributesBinding(replaces = ...) annotations still participate
            // in FIR merging, matching the IR fallback logic.
            contributionMappingsByClassId.toList().mapNotNull {
              (containerClassId, isBindingContainer) ->
              val isSurvivingContainer =
                isBindingContainer && containerClassId !in removedContributionClassIds
              if (!isSurvivingContainer) {
                return@mapNotNull null
              }

              val containerSymbol =
                containerClassId.toSymbol(session)?.expectAsOrNull<FirRegularClassSymbol>()
                  ?: return@mapNotNull null
              val localTypeResolver =
                typeResolverFactory.create(containerSymbol) ?: return@mapNotNull null
              val originClassId =
                containerSymbol.originClassId(session, localTypeResolver) ?: return@mapNotNull null
              if (originClassId in removedContributionClassIds) {
                return@mapNotNull null
              }
              val originClass =
                originClassId.toSymbol(session)?.expectAsOrNull<FirClassSymbol<*>>()
                  ?: return@mapNotNull null
              originClass
            },
          )
          .flatMap { contributingType ->
            val localTypeResolver =
              typeResolverFactory.create(contributingType) ?: return@flatMap emptySequence()

            contributingType
              .annotationsIn(session, session.classIds.allContributesAnnotationsWithContainers)
              .filter { it.resolvedScopeClassId(session, localTypeResolver) in scopes }
              .flatMap { annotation ->
                annotation.resolvedReplacedClassIds(session, localTypeResolver)
              }
          }
          .toMutableSet()

      // External contribution metadata uses its origin to identify the contribution.
      for ((replacedClassId, replacingOrigins) in externalReplacements) {
        if (replacingOrigins.any { it in survivingExternalOrigins }) {
          replacedClassIds += replacedClassId
        }
      }

      for (replacedClassId in replacedClassIds) {
        removeContribution(replacedClassId, unmatchedReplacements)

        // Remove contributions that have @Origin annotation pointing to the replaced class
        originToContributions[replacedClassId]?.forEach { contributionId ->
          removeContribution(contributionId, unmatchedReplacements)
        }
      }
    }

    if (unmatchedReplacements.isNotEmpty()) {
      session.metroFirBuiltIns.writeDiagnostic(
        "merging-unmatched-replacements-fir",
        { "${classLikeDeclaration.classId.safePathString}.txt" },
      ) {
        unmatchedReplacements.map { it.safePathString }.sorted().joinToString("\n")
      }
    }

    val declarationClassId = classLikeDeclaration.classId
    // Used to avoid promoting parents whose visibility is narrower than the graph. The generated
    // MetroContributionTo<Scope> intermediate is @Deprecated(HIDDEN) so it's invisible to
    // Kotlin's exposure check; MergedContributionChecker reports the Metro-specific error. But
    // promoting the parent directly would additionally trigger the builtin exposure diagnostic.
    // Effective visibility isn't resolved yet at supertype generation, so use raw visibility.
    val declarationVisibility = (classLikeDeclaration as? FirClass)?.visibility

    // Collect external contribution supertypes (they don't need the same filtering as native ones)
    val externalSupertypes =
      externalContributions
        .filter {
          it.originClassId in contributions
        } // Only include those not removed by exclusions/replacements
        .map { it.supertype }
        .toSet()

    return session.trace({ "Build supertypes" }, category = TraceCategories.FIR_SUPERTYPE) {
      contributions
        .flatMap { (parentClassId, metroContribution) ->
          // External contributions pass through directly
          if (metroContribution in externalSupertypes) {
            return@flatMap listOf(metroContribution)
          }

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
        // Deduplicate by classId. The same contribution type can appear under different keys
        // when discovered via both hint-based and external extension paths.
        .filterNot { it.classId in existingSupertypeClassIds }
        .distinctBy { it.classId }
        .sortedBy { it.classId?.asString() }
    }
  }

  /**
   * Walks this symbol and its containing-class chain and returns the narrowest raw visibility. Used
   * as a coarse stand-in for `effectiveVisibility`, which is not yet resolved during supertype
   * generation.
   */
  private fun FirClassLikeSymbol<*>.narrowestContainerVisibility(): Visibility {
    var narrowest: Visibility = visibility
    var current: FirClassLikeSymbol<*>? = getContainingClassSymbol()
    while (current != null) {
      val v = current.visibility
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
