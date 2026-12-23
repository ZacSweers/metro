// Copyright (C) 2025 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.ir

import androidx.collection.MutableScatterMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import dev.zacsweers.metro.compiler.MetroIds
import dev.zacsweers.metro.compiler.Origins
import dev.zacsweers.metro.compiler.api.GraphContribution
import dev.zacsweers.metro.compiler.asName
import dev.zacsweers.metro.compiler.computeOriginClassIdChain
import dev.zacsweers.metro.compiler.contributionsFor
import dev.zacsweers.metro.compiler.description
import dev.zacsweers.metro.compiler.expectAsOrNull
import dev.zacsweers.metro.compiler.fir.replacesArgument
import dev.zacsweers.metro.compiler.fir.resolveClassId
import dev.zacsweers.metro.compiler.fir.resolvedScopeClassId
import dev.zacsweers.metro.compiler.getAndAdd
import dev.zacsweers.metro.compiler.graph.explanation.BindingDeclaration
import dev.zacsweers.metro.compiler.graph.explanation.BindingExplanationCandidate
import dev.zacsweers.metro.compiler.ir.graph.generatedGraphExtensionData
import dev.zacsweers.metro.compiler.ir.graph.reporting.ContributionDecisionCapture
import dev.zacsweers.metro.compiler.ir.graph.reporting.bindingExplanationDeclaration
import dev.zacsweers.metro.compiler.mergeWithNativeContributions
import dev.zacsweers.metro.compiler.removes
import dev.zacsweers.metro.compiler.safePathString
import dev.zacsweers.metro.compiler.tracing.TraceScope
import dev.zacsweers.metro.compiler.tracing.trace
import java.util.SortedMap
import java.util.SortedSet
import org.jetbrains.kotlin.descriptors.ClassKind
import org.jetbrains.kotlin.descriptors.Modality
import org.jetbrains.kotlin.fir.expressions.FirGetClassCall
import org.jetbrains.kotlin.ir.builders.declarations.buildClass
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.declarations.IrDeclaration
import org.jetbrains.kotlin.ir.declarations.IrDeclarationWithName
import org.jetbrains.kotlin.ir.expressions.IrConstructorCall
import org.jetbrains.kotlin.ir.symbols.IrTypeParameterSymbol
import org.jetbrains.kotlin.ir.types.IrType
import org.jetbrains.kotlin.ir.types.defaultType
import org.jetbrains.kotlin.ir.types.typeWith
import org.jetbrains.kotlin.ir.util.addChild
import org.jetbrains.kotlin.ir.util.addFakeOverrides
import org.jetbrains.kotlin.ir.util.classId
import org.jetbrains.kotlin.ir.util.classIdOrFail
import org.jetbrains.kotlin.ir.util.copyTypeParametersFrom
import org.jetbrains.kotlin.ir.util.createThisReceiverParameter
import org.jetbrains.kotlin.ir.util.defaultType
import org.jetbrains.kotlin.ir.util.hasAnnotation
import org.jetbrains.kotlin.ir.util.parentAsClass
import org.jetbrains.kotlin.name.ClassId

@Inject
@SingleIn(GraphProcessingScope::class)
internal class IrContributionMerger(
  metroContext: IrMetroContext,
  private val contributionData: IrContributionData,
  private val extensionContributions: IrExtensionContributions.Factory,
) : IrMetroContext by metroContext {

  // All cache access stays on the main compiler thread.

  // Cache for scope-based contributions (before exclusions/replacements).
  private val scopeContributionsCache =
    MutableScatterMap<ScopedContributionsCacheKey, ScopedContributions>()

  // Cache for fully processed contributions (after exclusions/replacements).
  private val mergedContributionsCache = MutableScatterMap<ContributionsCacheKey, IrContributions>()

  // Cache for parent exclusions by starting class - avoids recomputing hierarchy walks.
  private val parentExcludedCache = MutableScatterMap<ClassId, Set<ClassId>>()

  private data class ScopedContributions(
    val allContributions: Map<ClassId, List<IrType>>,
    val bindingContainers: Map<ClassId, IrClass>,
    val directSupertypes: Map<ClassId, IrClass>,
    val originToContributions: Map<ClassId, Set<ClassId>>,
    val contributionSources: Map<ClassId, ClassId>,
  )

  private data class ScopedContributionsCacheKey(
    val allScopes: Set<ClassId>,
    val caller: IrDeclaration,
  )

  private data class ContributionsCacheKey(
    val primaryScope: ClassId,
    val allScopes: Set<ClassId>,
    val excluded: Set<ClassId>,
    val caller: IrDeclaration,
    val graph: ClassId?,
  )

  private fun IrClass.originClassIdChain(callingDeclaration: IrDeclaration): List<ClassId> {
    return computeOriginClassIdChain(
      startClass = this,
      originClassId = { currentClass -> currentClass.originClassId() },
      resolveClass = { originClassId -> callingDeclaration.lookupClass(originClassId)?.owner },
    )
  }

  context(traceScope: TraceScope)
  fun computeContributions(
    graphLikeAnnotation: IrConstructorCall,
    graphType: IrType,
    callingDeclaration: IrDeclaration,
    parentExclusionDeclaration: IrDeclaration = callingDeclaration,
  ): IrContributions? {
    val sourceScope = graphLikeAnnotation.scopeClassOrNull()
    val scope = sourceScope?.classId

    if (scope != null) {
      val additionalScopes = graphLikeAnnotation.additionalScopes().mapToClassIds()

      val allScopes =
        if (additionalScopes.isEmpty()) {
          setOf(scope)
        } else {
          buildSet {
            add(scope)
            addAll(additionalScopes)
          }
        }
      val excluded = graphLikeAnnotation.excludedClasses().mapToClassIds()
      return computeContributions(
          scope,
          allScopes,
          excluded + parentExcluded(parentExclusionDeclaration),
          callingDeclaration,
          graphType.rawType().classId,
        )
        ?.withGraphType(graphType, callingDeclaration)
    } else {
      return null
    }
  }

  // Dynamic graphs can share a scope and a call site while requesting different type arguments.
  // Only the selected descriptors belong in the cache. Bind them for each implementation.
  private fun IrContributions.withGraphType(
    graphType: IrType,
    caller: IrDeclaration,
  ): IrContributions {
    if (extensionSupertypes.isEmpty()) {
      return this
    }

    val resolver = extensionContributions.create(graphType.requireSimpleType(caller), caller)
    val combined = supertypes.toSortedSet(supertypes.comparator())
    for (existing in supertypes) {
      val id = existing.rawType().classIdOrFail
      resolver.add(id, existing, id)
      resolver.addInheritedTypes(existing, id)
    }

    for (contribution in extensionSupertypes) {
      val type = resolver.resolve(contribution) ?: continue
      if (resolver.add(contribution.classId, type, contribution.originClassId)) {
        resolver.addInheritedTypes(type, contribution.originClassId)
        combined.add(type)
      }
    }

    return copy(supertypes = combined)
  }

  /**
   * Computes and caches parent exclusions incrementally. Each cache entry contains the cumulative
   * exclusions for that class and all its parents, so lookups at any level in the hierarchy are
   * O(1) after the first computation.
   */
  private fun parentExcluded(callingDeclaration: IrDeclaration): Set<ClassId> {
    val startingClass = callingDeclaration as? IrClass ?: return emptySet()
    return parentExcludedForClass(startingClass)
  }

  private fun parentExcludedForClass(irClass: IrClass): Set<ClassId> {
    val classId = irClass.classId ?: return emptySet()

    // Check cache first - this includes all exclusions from this level and above
    parentExcludedCache[classId]?.let {
      return it
    }

    // Compute this level's own exclusions
    val thisLevelExclusions =
      irClass.sourceGraphIfMetroGraph
        .annotationsIn(metroSymbols.classIds.graphLikeAnnotations)
        .firstOrNull()
        ?.excludedClasses()
        ?.mapToClassIds()
        .orEmpty()

    // Get parent's cumulative exclusions (recursively, which also caches intermediate levels)
    val parentExclusions =
      irClass.generatedGraphExtensionData?.let { parentExcludedForClass(it.parentGraph) }.orEmpty()

    // Combine and cache the cumulative result
    val totalExclusions =
      if (parentExclusions.isEmpty()) {
        thisLevelExclusions
      } else if (thisLevelExclusions.isEmpty()) {
        parentExclusions
      } else {
        thisLevelExclusions + parentExclusions
      }

    parentExcludedCache[classId] = totalExclusions
    return totalExclusions
  }

  context(traceScope: TraceScope)
  fun computeContributions(
    primaryScope: ClassId,
    allScopes: Set<ClassId>,
    excluded: Set<ClassId>,
    callingDeclaration: IrDeclaration,
    receivingGraph: ClassId? = (callingDeclaration as? IrClass)?.classId,
  ): IrContributions? =
    trace("Compute contributions") {
      if (allScopes.isEmpty()) return@trace null

      // Track scope hint lookups before checking caches to ensure all callers
      // register their IC dependency, even when hitting a cached result
      for (scope in allScopes) {
        contributionData.trackScopeHintLookup(scope, callingDeclaration)
      }

      // Layer 2: Check if we have a fully processed result cached
      val cacheKey =
        ContributionsCacheKey(primaryScope, allScopes, excluded, callingDeclaration, receivingGraph)
      mergedContributionsCache[cacheKey]?.let {
        return@trace it
      }

      // Layer 1: Get or compute scoped contributions (before exclusions/replacements)
      val scopedContributions =
        scopeContributionsCache.getOrPut(
          ScopedContributionsCacheKey(allScopes, callingDeclaration),
        ) {
          trace("Compute contributions for $allScopes") {
            // Get all contributions and binding containers
            val allContributions =
              allScopes
                .flatMap { contributionData.getContributions(it, callingDeclaration) }
                .groupByTo(mutableMapOf()) {
                  // For Metro contributions, we need to check the parent class ID
                  // This is always the `MetroContribution`, the contribution's parent is the actual
                  // class
                  it.rawType().classIdOrFail.outerClassId!!
                }

            val bindingContainers =
              allScopes
                .flatMap {
                  contributionData.getBindingContainerContributions(it, callingDeclaration)
                }
                .associateBy { it.classIdOrFail }

            // Direct interfaces have no generated marker to promote.
            val directSupertypes =
              allScopes
                .flatMap { contributionData.getDirectSupertypes(it, callingDeclaration) }
                .associateBy { it.classIdOrFail }

            // Build a cache of origin class -> contribution classes mappings upfront
            // This maps from an origin class to all contributions that have an @Origin pointing to
            // it
            val originToContributions = mutableMapOf<ClassId, MutableSet<ClassId>>()
            // Reuse the resolved origin chains to name authored declarations in reports.
            val contributionSources =
              if (reports != null) mutableMapOf<ClassId, ClassId>() else null

            // Check regular contributions (with nested `MetroContribution` classes)
            for ((contributionClassId, contributions) in allContributions) {
              // Get the actual contribution class (nested `MetroContribution`)
              val contributionClass = contributions.firstOrNull()?.rawTypeOrNull()
              if (contributionClass != null) {
                // @Origin is usually present on the contribution container (the parent class).
                // MetroContribution nested classes generated from those containers don't always
                // carry that annotation, so fall back to the parent to preserve replacement
                // behavior in IR-only graph-extension merging.
                val originChain =
                  contributionClass.originClassIdChain(callingDeclaration).ifEmpty {
                    contributionClass.parentAsClass.originClassIdChain(callingDeclaration)
                  }
                for (originClassId in originChain) {
                  originToContributions.getAndAdd(originClassId, contributionClassId)
                }
                contributionSources?.put(
                  contributionClassId,
                  originChain.lastOrNull() ?: contributionClassId,
                )
              }
            }

            // Also check binding containers (e.g., @ContributesTo classes)
            for ((containerClassId, containerClass) in bindingContainers) {
              val originChain = containerClass.originClassIdChain(callingDeclaration)
              for (originClassId in originChain) {
                originToContributions.getAndAdd(originClassId, containerClassId)
              }
              contributionSources?.put(
                containerClassId,
                originChain.lastOrNull() ?: containerClassId,
              )
            }

            // Also check direct supertype contributions. In IR-only mode, @ContributesTo
            // interfaces can be added both as direct graph supertypes and as binding containers.
            // Replacements/exclusions need to prune both views of the same source interface.
            for ((externalClassId, externalClass) in directSupertypes) {
              val originChain = externalClass.originClassIdChain(callingDeclaration)
              for (originClassId in originChain) {
                originToContributions.getAndAdd(originClassId, externalClassId)
              }
              contributionSources?.put(externalClassId, originChain.lastOrNull() ?: externalClassId)
            }

            ScopedContributions(
              allContributions,
              bindingContainers,
              directSupertypes,
              originToContributions,
              contributionSources.orEmpty(),
            )
          }
        }

      val external =
        contributionData.contributionProviders.contributionsFor(allScopes, receivingGraph)
      val presentIds = buildSet {
        external.mapTo(this) { it.originClassId }
        addAll(scopedContributions.allContributions.keys)
        addAll(scopedContributions.bindingContainers.keys)
        addAll(scopedContributions.directSupertypes.keys)
      }

      val decisionCapture =
        if (reports != null) {
          ContributionDecisionCapture(
            (callingDeclaration as? IrDeclarationWithName)?.bindingExplanationDeclaration(),
            scopedContributions.contributionSources,
          )
        } else {
          null
        }

      val origins = scopedContributions.originsWithExtensions(external, callingDeclaration)
      val nestedFactories = scopedContributions.nestedFactories(presentIds, excluded)
      val plan =
        trace("Process exclusions and replacements") {
          external.mergeWithNativeContributions(
            presentIds = presentIds,
            excluded = excluded,
            originToIds = origins,
            nestedChildrenOf = { nestedFactories[it].orEmpty() },
            replacementsFrom = { survivors ->
              decisionCapture?.excluded(presentIds - survivors)
              scopedContributions.replacementsFrom(
                survivors,
                allScopes,
                callingDeclaration,
                decisionCapture,
              )
            },
          )
        }

      if (plan.unmatchedExclusions.isNotEmpty()) {
        writeDiagnostic(
          "merging-unmatched-exclusions-ir",
          { "${primaryScope.safePathString}.txt" },
        ) {
          plan.unmatchedExclusions.map { it.safePathString }.sorted().joinToString("\n")
        }
      }

      if (plan.unmatchedReplacements.isNotEmpty()) {
        writeDiagnostic(
          "merging-unmatched-replacements-ir",
          { "${primaryScope.safePathString}.txt" },
        ) {
          plan.unmatchedReplacements.map { it.safePathString }.sorted().joinToString("\n")
        }
      }

      // Supertype chunking distinguishes native markers from raw supertypes by annotation.
      val combinedSupertypes =
        sortedSetOf<IrType>(compareBy { it.rawType().classIdOrFail.toString() })
      for ((id, contributions) in scopedContributions.allContributions) {
        if (id !in plan.removed) {
          combinedSupertypes.addAll(contributions)
        }
      }

      for ((id, irClass) in scopedContributions.directSupertypes) {
        if (id !in plan.removed) {
          combinedSupertypes.add(irClass.defaultType)
        }
      }

      val bindingContainers = sortedMapOf<ClassId, IrClass>(compareBy { it.toString() })
      for ((id, container) in scopedContributions.bindingContainers) {
        if (id !in plan.removed) {
          bindingContainers[id] = container
        }
      }

      val extensionSupertypes = buildList {
        for (contribution in external) {
          if (plan.removes(contribution)) {
            continue
          }

          if (contribution is GraphContribution.BindingContainer) {
            val container = callingDeclaration.lookupClass(contribution.classId)?.owner
            if (container == null) {
              reportCompat(
                callingDeclaration,
                metroDiagnostics.DEPENDENCY_GRAPH_ERROR,
                "Cannot resolve ${contribution.description}.",
              )
              continue
            }

            trackClassLookup(callingDeclaration, container)
            bindingContainers[contribution.classId] = container
          } else {
            add(contribution)
          }
        }
      }

      val decisions = decisionCapture?.snapshot(plan.removed, origins)
      val result =
        IrContributions(
          primaryScope,
          allScopes,
          combinedSupertypes,
          bindingContainers,
          decisions.orEmpty(),
          extensionSupertypes,
        )

      mergedContributionsCache[cacheKey] = result
      return@trace result
    }

  /** Graph-specific contributions can have their own @Origin chains outside the scope cache. */
  private fun ScopedContributions.originsWithExtensions(
    contributions: List<GraphContribution>,
    caller: IrDeclaration,
  ): Map<ClassId, Set<ClassId>> {
    if (contributions.isEmpty()) {
      return originToContributions
    }

    val origins = originToContributions.toMutableMap()
    for (id in contributions.mapTo(mutableSetOf()) { it.originClassId }) {
      val declaration = caller.lookupClass(id)?.owner ?: continue
      for (origin in declaration.originClassIdChain(caller)) {
        origins[origin] = origins[origin].orEmpty() + id
      }
    }

    return origins
  }

  private fun ScopedContributions.nestedFactories(
    presentIds: Set<ClassId>,
    excluded: Set<ClassId>,
  ): Map<ClassId, Set<ClassId>> {
    if (excluded.isEmpty()) {
      return emptyMap()
    }

    val factories = mutableMapOf<ClassId, MutableSet<ClassId>>()
    for (id in presentIds) {
      val parent = id.outerClassId ?: continue
      if (parent !in excluded) {
        continue
      }

      // In FIR generation mode the contributed type is a marker inside the factory.
      val direct = bindingContainers[id] ?: directSupertypes[id]
      val declaration =
        direct ?: allContributions[id]?.firstOrNull()?.rawTypeOrNull()?.parentAsClass
      if (
        declaration?.isAnnotatedWithAny(metroSymbols.classIds.graphExtensionFactoryAnnotations) ==
          true
      ) {
        factories.getAndAdd(parent, id)
      }
    }

    return factories
  }

  private fun ScopedContributions.replacementsFrom(
    survivors: Set<ClassId>,
    allScopes: Set<ClassId>,
    callingDeclaration: IrDeclaration,
    decisionCapture: ContributionDecisionCapture?,
  ): Set<ClassId> {
    val replacements = mutableSetOf<ClassId>()

    fun collect(irClass: IrClass) {
      // A class can contribute to several scopes with different replacements in each one.
      val replacedClasses =
        irClass.repeatableAnnotationsIn(
          metroSymbols.classIds.allContributesAnnotationsWithContainers,
          irBody = { annotations ->
            annotations
              .filter { it.scopeOrNull() in allScopes }
              .flatMap { annotation -> annotation.replacedClasses() }
              .mapNotNull { replacedClass -> replacedClass.classType.rawType().classId }
          },
          firBody = { session, annotations ->
            annotations
              .filter { it.resolvedScopeClassId(session) in allScopes }
              .flatMap { it.replacesArgument(session)?.argumentList?.arguments.orEmpty() }
              .mapNotNull {
                it.expectAsOrNull<FirGetClassCall>()?.resolveClassId(session)
              }
          },
        )

      var declaration: BindingDeclaration? = null
      for (replacedClassId in replacedClasses) {
        replacements += replacedClassId
        if (decisionCapture != null) {
          val source = declaration ?: irClass.bindingExplanationDeclaration()
          declaration = source
          decisionCapture.replaces(source, replacedClassId)
        }
      }
    }

    // The contributing class owns the annotations on each nested MetroContribution marker.
    for ((id, contributions) in allContributions) {
      if (id in survivors) {
        contributions.firstOrNull()?.rawTypeOrNull()?.parentAsClass?.let(::collect)
      }
    }

    for ((id, container) in bindingContainers) {
      if (id in survivors) {
        collect(container)
      }
    }

    for ((id, supertype) in directSupertypes) {
      if (id in survivors) {
        collect(supertype)
      }
    }

    // Generated provider containers carry @Origin. The graph owns the lookup when the original
    // @ContributesBinding declaration comes from a dependency.
    for ((id, container) in bindingContainers) {
      if (id !in survivors) {
        continue
      }

      val originClassId = container.originClassId() ?: continue
      callingDeclaration.lookupClass(originClassId)?.owner?.let(::collect)
    }

    return replacements
  }
}

internal data class IrContributions(
  val primaryScope: ClassId?,
  val allScopes: Set<ClassId>,
  /**
   * All supertype contributions for the graph, sorted deterministically. Includes native nested
   * `MetroContribution` markers as well as raw supertypes from direct `@ContributesTo` interfaces
   * and compiler extensions (e.g., Hilt entry points). Downstream code distinguishes them by
   * annotation in [computePromotedParents].
   */
  val supertypes: SortedSet<IrType>,
  // Deterministic sort
  val bindingContainers: SortedMap<ClassId, IrClass>,
  /** Removals captured during this merge when graph reports are enabled. */
  val contributionDecisions: List<BindingExplanationCandidate> = emptyList(),
  val extensionSupertypes: List<GraphContribution> = emptyList(),
)

/**
 * For each `MetroContribution` marker in [contributions], returns its parent contributing interface
 * if that parent is not already a direct supertype of [ownerGraph]. Raw supertypes are left as-is,
 * including nested direct `@ContributesTo` interfaces whose containing class is not a contribution.
 */
internal fun computePromotedParents(
  contributions: IrContributions,
  ownerGraph: IrClass,
): Map<IrType, IrType> {
  val existing = ownerGraph.superTypes.mapNotNullTo(mutableSetOf()) { it.rawTypeOrNull()?.classId }
  return buildMap {
    for (marker in contributions.supertypes) {
      val markerClass = marker.rawType()
      if (!markerClass.hasAnnotation(MetroIds.ClassIds.metroContribution)) {
        continue
      }
      val parentClass = markerClass.parent as? IrClass ?: continue
      val parentClassId = parentClass.classId ?: continue
      if (!existing.add(parentClassId)) continue
      put(marker, parentClass.symbol.defaultType)
    }
  }
}

/**
 * Groups [markers] into synthetic chunk interfaces nested under [ownerGraph]. Each chunk holds at
 * most `merged-supertype-chunk-size` markers. Promoted parents don't count toward that limit. When
 * [promotedParents] supplies a parent for a marker, the parent goes into the same chunk as its
 * marker.
 *
 * When the option is below 2 or the input fits in a single chunk, the input is returned flat
 * (markers and any promoted parents inline) without producing chunk classes.
 *
 * Chunks carry [Origins.ContributionSupertypeChunk] so downstream supertype walkers (notably
 * binding-alias creation) can identify and skip them.
 */
context(traceScope: TraceScope)
internal fun IrMetroContext.chunkSupertypesIfNeeded(
  markers: SortedSet<IrType>,
  ownerGraph: IrClass,
  promotedParents: Map<IrType, IrType> = emptyMap(),
): Collection<IrType> {
  val chunkSize = options.mergedSupertypeChunkSize
  if (chunkSize < 2 || markers.size <= chunkSize) {
    return markers.flatMap { listOfNotNull(it, promotedParents[it]) }
  }
  return trace("Chunk merged supertypes") {
    markers.chunked(chunkSize).mapIndexed { index, chunk ->
      val supertypes = chunk.flatMap { marker -> listOfNotNull(marker, promotedParents[marker]) }
      val generic =
        if (ownerGraph.typeParameters.isEmpty()) {
          false
        } else {
          val referenced = mutableSetOf<IrTypeParameterSymbol>()
          for (type in supertypes) {
            type.collectTypeParameters(referenced)
          }

          ownerGraph.typeParameters.any { it.symbol in referenced }
        }

      val chunkClass =
        irFactory
          .buildClass {
            name = "ContributionChunk_$index".asName()
            kind = ClassKind.INTERFACE
            modality = Modality.ABSTRACT
            // Match the owner graph impl so the chunks aren't more or less visible than the
            // class that references them.
            visibility = ownerGraph.visibility
            origin = Origins.ContributionSupertypeChunk
          }
          .apply {
            if (generic) {
              // A nested interface can't reference the enclosing graph's type parameters directly.
              typeParameters = copyTypeParametersFrom(ownerGraph)
              val remapper = typeRemapperFor(typeParameters.map { it.defaultType }, ownerGraph)
              superTypes = supertypes.map(remapper::remapType)
            } else {
              superTypes = supertypes
            }

            createThisReceiverParameter()
            ownerGraph.addChild(this)
            addFakeOverrides(irTypeSystemContext)
          }

      if (generic) {
        chunkClass.typeWith(ownerGraph.typeParameters.map { it.defaultType })
      } else {
        chunkClass.symbol.defaultType
      }
    }
  }
}
