// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.idea.model

import com.intellij.openapi.progress.ProgressManager
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.psi.PsiElement
import com.intellij.psi.SmartPsiElementPointer
import dev.zacsweers.metro.compiler.graph.applyExcludesAndReplaces
import dev.zacsweers.metro.compiler.graph.computeLowerPriorityContributions
import dev.zacsweers.metro.compiler.graph.computeMergePlan
import dev.zacsweers.metro.idea.checkCanceledEvery
import java.util.IdentityHashMap
import java.util.concurrent.ConcurrentHashMap
import org.jetbrains.kotlin.analysis.api.projectStructure.KaModule
import org.jetbrains.kotlin.name.ClassId
import org.jetbrains.kotlin.psi.KtElement

/**
 * Project-wide snapshot of Metro declarations, built from stub indexes + the Analysis API.
 *
 * Resolution starts with project-wide key matches, then filters those candidates through each
 * graph's aggregation context for editor features that need graph membership. Context-sensitive
 * queries use an operation-owned [BindingResolutionSession].
 */
internal class BindingIndex private constructor(data: FrozenBindingIndexData) {
  val generationToken = data.generationToken
  val bindings = data.bindings
  val consumers = data.consumers
  val graphs = data.graphs
  val contributions = data.contributions
  val assistedSites = data.assistedSites
  val bindingContainers = data.bindingContainers
  private val incompleteClassBindings = data.incompleteClassBindings
  val dynamicGraphs = data.dynamicGraphs
  internal val resolutionInputs = data.resolutionInputs
  private val lookups = data.lookups

  /** Creates mutable query state for one operation. Concurrent access is unsupported. */
  fun createResolutionSession(): BindingResolutionSession = BindingResolutionSession(this)

  /** Creates a session for [block]'s queries. */
  fun <T> withResolutionSession(block: (BindingResolutionSession) -> T): T {
    return block(createResolutionSession())
  }

  internal fun bindingsFor(
    session: BindingResolutionSession,
    consumer: ConsumerEntry,
  ): List<KaBinding> {
    val view = session.resolutionViewFor(consumer.sourceIdentity, consumer.pointer)
    return visibleBindingsFor(consumer, view?.module, view?.resolutionScope).filterNot {
      it.isValidationOnlyAssistedTarget()
    }
  }

  internal fun bindingsFor(
    session: BindingResolutionSession,
    consumer: ConsumerEntry,
    queryContext: GraphQueryContext,
  ): List<KaBinding> {
    val plan = editorPlan(session, queryContext)
    val visible =
      visibleBindingsFor(consumer, queryContext.graphModule, queryContext.resolutionScope)
    return filterBindingsInContext(consumer, visible, plan)
  }

  internal fun resolveConsumer(
    session: BindingResolutionSession,
    consumer: ConsumerEntry,
  ): ConsumerResolution {
    return session.consumerResolution(consumer) {
      buildConsumerResolution(session, consumer)
    }
  }

  private fun buildConsumerResolution(
    session: BindingResolutionSession,
    consumer: ConsumerEntry,
  ): ConsumerResolution {
    val consumerView = session.resolutionViewFor(consumer.sourceIdentity, consumer.pointer)
    val global =
      visibleBindingsFor(consumer, consumerView?.module, consumerView?.resolutionScope).filterNot {
        it.isValidationOnlyAssistedTarget()
      }
    if (graphs.isEmpty()) {
      return ConsumerResolution(global, emptyMap(), hasGraphs = false, index = this)
    }

    val perContext = LinkedHashMap<GraphContext, List<KaBinding>>()
    val visibleByModule = HashMap<KaModule, List<KaBinding>>()
    for (context in candidateContextsFor(session, consumer)) {
      ProgressManager.checkCanceled()
      val queryContext = queryContext(session, context) ?: continue
      val plan = editorPlan(session, queryContext)
      if (!isConsumerInContext(consumer, plan)) continue
      val visible =
        visibleByModule.getOrPut(queryContext.graphModule) {
          visibleBindingsFor(
            consumer,
            queryContext.graphModule,
            queryContext.resolutionScope,
          )
        }
      perContext[context] = filterBindingsInContext(consumer, visible, plan)
    }
    return ConsumerResolution(global, perContext, hasGraphs = true, index = this)
  }

  private fun candidateContextsFor(
    session: BindingResolutionSession,
    consumer: ConsumerEntry,
  ): List<GraphContext> {
    val graphId = consumer.graphId
    if (graphId != null) {
      val candidateGraphs = lookups.graphsByReachableAncestor[graphId].orEmpty()
      return buildList {
        for ((index, graph = value) in candidateGraphs.withIndex()) {
          checkCanceledEvery(index)
          for (context in session.contextsFor(graph)) {
            ProgressManager.checkCanceled()
            // A graph may have several parent paths. Keep only paths containing this consumer's
            // owner.
            if (graphId in context.graphIds) add(context)
          }
        }
      }
    }

    // A contributed class can still be injected in graphs outside its contribution scopes.
    val originClassId = consumer.originClassId
    val hasImplicitOrigin =
      originClassId != null &&
        lookups.bindingsByOrigin[originClassId].orEmpty().any {
          it is KaBinding.ConstructorInjected || it is KaBinding.AssistedFactory
        }
    if (consumer.contributionScopes.isNotEmpty() && !hasImplicitOrigin) {
      val candidateGraphs = linkedSetOf<KaGraphDeclaration>()
      for ((index, scope = value) in consumer.contributionScopes.withIndex()) {
        checkCanceledEvery(index)
        candidateGraphs += lookups.graphsByReachableScope[scope].orEmpty()
      }
      val contexts = linkedSetOf<GraphContext>()
      for ((index, graph = value) in candidateGraphs.withIndex()) {
        checkCanceledEvery(index)
        contexts += session.contextsFor(graph)
      }
      return contexts.toList()
    }

    return session.allGraphContexts()
  }

  /**
   * Filters [visible] candidates through graph membership and selects their binding tier.
   * Consumer-site membership is checked separately so applicable contexts remain represented when
   * this returns an empty binding list.
   */
  private fun filterBindingsInContext(
    consumer: ConsumerEntry,
    visible: List<KaBinding>,
    plan: GraphQueryPlan,
  ): List<KaBinding> {
    val selection = editorBindingSelection(consumer, visible, plan) ?: return emptyList()
    return selection.bindings.filterNot { it.isValidationOnlyAssistedTarget() }
  }

  private fun editorBindingSelection(
    consumer: ConsumerEntry,
    candidates: List<KaBinding>,
    plan: GraphQueryPlan,
  ): KaBindingSelection? {
    val available = applyReplaces(candidates.filter { isBindingInContext(it, plan) })
    val isAccessor = consumer.graphRequestKind == ConsumerEntry.GraphRequestKind.ACCESSOR
    return selectBindingsForKey(consumer.contextKey, plan, available, isGraphRoot = isAccessor)
  }

  /** Explains one exact graph path using the same membership and precedence as editor queries. */
  internal fun explainBindings(
    session: BindingResolutionSession,
    consumer: ConsumerEntry,
    queryContext: GraphQueryContext,
  ): BindingExplanation {
    val plan = editorPlan(session, queryContext)
    val candidates = candidateBindingsFor(consumer)
    val selection = editorBindingSelection(consumer, candidates, plan)
    val alternatives =
      bindingsWithType(consumer.key).filter { it.typeKey.qualifier != consumer.key.qualifier }
    return explainBindingSelection(
      queryContext.graphContext,
      consumer,
      selection,
      candidates + alternatives,
    ) {
      bindingRejection(it, plan)
    }
  }

  internal fun bindingsForKey(
    key: KaTypeKey,
    plan: GraphQueryPlan,
  ): List<KaBinding> {
    // Membership filtering already applies context-wide excludes and replaces from this plan.
    return lookups.bindingsByKey[key].orEmpty().withoutDuplicateAssistedFactories(key).filter {
      isBindingInContext(it, plan)
    }
  }

  /** Accessors expose only direct keys. Private elements of a collection keep their own keys. */
  internal fun privateBindingsForKey(key: KaTypeKey, plan: GraphQueryPlan): List<KaBinding> {
    val candidates = lookups.bindingsByKey[key] ?: return emptyList()
    if (candidates.none { it.isGraphPrivate }) {
      return emptyList()
    }

    return candidates.filter { it.isGraphPrivate && isBindingInContext(it, plan) }
  }

  /**
   * Looks up the injected class declaration without requiring a specialized constructor binding.
   * Override detection also checks keys that no graph member requests.
   */
  internal fun injectedClassDeclaration(
    key: KaTypeKey,
    plan: GraphQueryPlan,
  ): KaBinding.ConstructorInjected? {
    if (key.type.isMarkedNullable || key.type.hasStarArgument) {
      return null
    }

    val classId = key.type.classId ?: return null
    for (binding in lookups.bindingsByOrigin[classId].orEmpty()) {
      if (binding !is KaBinding.ConstructorInjected) {
        continue
      }

      val qualifierMatches = key.qualifier == null || key.qualifier == binding.classQualifier
      if (qualifierMatches && isBindingInContext(binding, plan)) {
        return binding
      }
    }

    return null
  }

  /** Whether any generic provider or binds declaration exists. Most projects have none. */
  internal val hasGenericBindings: Boolean
    get() = lookups.genericBindingsByRawKey.isNotEmpty()

  /**
   * Requests for the same generic declaration and key share one binding when their recorded
   * hierarchies agree. Only snapshot matches belong in this index.
   */
  private val derivedBindings = ConcurrentHashMap<DerivedBindingCacheKey, DerivedBindingResult>()

  /**
   * Returns [template]'s derived binding for [key], or null when its pattern doesn't apply.
   *
   * Without [verifier], bounds the snapshots can't decide are treated as holding. With it, a match
   * that left a bound unchecked is matched again through [verifier]. Matches the snapshots fully
   * decided are reused from this index's cache.
   */
  internal fun derivedBindingFor(
    template: KaBinding,
    key: KaTypeKey,
    verifier: DerivedBindingVerifier? = null,
  ): KaBinding? {
    val binding = snapshotDerivedBindingFor(template, key)
    if (verifier == null || binding == null) {
      return binding
    }

    val boundsVerified = checkNotNull(binding.derivation).boundsVerified
    if (boundsVerified) {
      return binding
    }

    return verifier.verifiedBinding(template, key)
  }

  private fun snapshotDerivedBindingFor(template: KaBinding, key: KaTypeKey): KaBinding? {
    val cacheKey = DerivedBindingCacheKey(template, key)
    val cached = derivedBindings[cacheKey]
    if (cached != null) {
      return cached.binding
    }

    val result = DerivedBindingResult(matchGenericBinding(template, key))
    return (derivedBindings.putIfAbsent(cacheKey, result) ?: result).binding
  }

  /**
   * Enabled generic declarations in [plan]'s graph whose raw class and qualifier match [key].
   *
   * A declaration owned by a nearer graph in the extension chain shadows an alpha-equivalent one
   * owned by a farther graph. Equivalent declarations on the same level all remain, so the derived
   * stage reports them as ambiguous.
   */
  internal fun derivedCandidates(
    key: KaTypeKey,
    plan: GraphQueryPlan,
    onlyDynamic: Boolean = false,
  ): List<KaBinding> {
    val lookupKey = key.genericLookupKey() ?: return emptyList()
    val templates = lookups.genericBindingsByRawKey[lookupKey] ?: return emptyList()

    val dynamicContainers =
      plan.structure.queryContext.graphContext.dynamicGraph?.containerKeys.orEmpty()
    val available = templates.filterIndexed { index, template ->
      checkCanceledEvery(index)
      // A child's static declaration can't shadow a dynamic provider inherited from its parent.
      if (onlyDynamic && template.includedContainerKey !in dynamicContainers) {
        return@filterIndexed false
      }

      val isEnabled = template.genericSignature?.isEnabled == true
      isEnabled && isBindingInContext(template, plan)
    }

    return dropShadowedGenericBindings(available, plan)
  }

  private fun dropShadowedGenericBindings(
    candidates: List<KaBinding>,
    plan: GraphQueryPlan,
  ): List<KaBinding> {
    val chain = plan.structure.queryContext.graphContext.chain
    if (candidates.size < 2 || chain.size < 2) {
      return candidates
    }

    val ownerDepths = candidates.mapIndexed { index, candidate ->
      checkCanceledEvery(index)
      val depth = chain.indexOfFirst { graph -> isBindingOwnedByGraph(candidate, graph, plan) }
      if (depth < 0) {
        chain.size
      } else {
        depth
      }
    }

    return candidates.filterIndexed { index, candidate ->
      checkCanceledEvery(index)
      candidates.indices.none { otherIndex ->
        val isNearer = ownerDepths[otherIndex] < ownerDepths[index]
        isNearer && candidates[otherIndex].isAlphaEquivalentTo(candidate)
      }
    }
  }

  /** Generic declarations that could derive [consumer]'s key, regardless of graph membership. */
  internal fun genericBindingsFor(consumer: ConsumerEntry): List<KaBinding> {
    val lookupKey = consumer.key.genericLookupKey() ?: return emptyList()
    return lookups.genericBindingsByRawKey[lookupKey].orEmpty()
  }

  /** Consumers whose raw class and qualifier match a generic declaration's pattern. */
  internal fun consumersForGenericBinding(template: KaBinding): List<ConsumerEntry> {
    val lookupKey = template.typeKey.genericLookupKey() ?: return emptyList()
    return lookups.consumersByRawKey[lookupKey].orEmpty()
  }

  /** All indexed bindings for the same unqualified type, regardless of graph membership. */
  fun bindingsWithType(key: KaTypeKey): List<KaBinding> {
    return lookups.bindingsByType[key.type].orEmpty().withoutDuplicateAssistedFactories()
  }

  /** Type-level factory checks use module visibility, not a graph's binding exclusions. */
  fun assistedFactoryForType(
    key: KaTypeKey,
    queryContext: GraphQueryContext,
  ): KaBinding.AssistedFactory? {
    for (binding in bindingsWithType(key)) {
      if (binding is KaBinding.AssistedFactory && isVisibleFrom(binding, queryContext)) {
        return binding
      }
    }
    return null
  }

  /** Known assisted factories creating [key], regardless of graph membership. */
  fun assistedFactoriesForTarget(key: KaTypeKey): List<KaBinding.AssistedFactory> {
    return lookups.assistedFactoriesByTarget[key].orEmpty().withoutDuplicateAssistedFactories()
  }

  /** Why dependency discovery stopped for this binding in the graph's compilation module. */
  fun incompleteClassBindingReason(
    binding: KaBinding,
    queryContext: GraphQueryContext,
  ): String? {
    if (incompleteClassBindings.isEmpty()) return null
    val boundaries = incompleteClassBindings[queryContext.graphModule] ?: return null
    val file = binding.pointer.virtualFile ?: return null
    return boundaries[ClassBindingIdentity(binding.typeKey, binding.originClassId, file)]
  }

  /** Indexed source sites for [key], used when a graph diagnostic needs its real declaration. */
  fun consumerEntriesForKey(key: KaTypeKey): List<ConsumerEntry> {
    return lookups.consumersByKey[key].orEmpty()
  }

  internal fun multibindingContributions(
    multibindingId: String,
    plan: GraphQueryPlan,
  ): List<KaBinding> {
    return lookups.contributionsByMultibindingId[multibindingId].orEmpty().filter {
      isBindingInContext(it, plan)
    }
  }

  internal fun bindingsInContext(
    session: BindingResolutionSession,
    queryContext: GraphQueryContext,
  ): List<KaBinding> {
    val plan = editorPlan(session, queryContext)
    val result = buildList {
      for ((index, binding = value) in bindings.withIndex()) {
        checkCanceledEvery(index)
        if (!binding.isValidationOnlyAssistedTarget() && isBindingInContext(binding, plan)) {
          add(binding)
        }
      }
    }
    return result.withoutDuplicateAssistedFactories()
  }

  /** The consumer sites declared on [graph] itself, used as seal roots. */
  fun accessorsFor(graph: KaGraphDeclaration): List<ConsumerEntry> {
    return lookups.accessorsByGraph[graph.declarationId].orEmpty().filter {
      it.graphContribution == null
    }
  }

  internal fun accessorsFor(
    session: BindingResolutionSession,
    queryContext: GraphQueryContext,
  ): List<ConsumerEntry> {
    val accessors = graphComposition(session, queryContext).accessors
    if (accessors.none { it.assistedAccessorKey != null }) {
      return accessors
    }
    val structure = structureFor(session, queryContext)
    return accessors.filter { isSelectedAssistedRequest(it, structure) }
  }

  internal fun graphComposition(
    session: BindingResolutionSession,
    queryContext: GraphQueryContext,
    graph: KaGraphDeclaration = queryContext.graphContext.graph,
  ): GraphComposition {
    val selected = selectedGraphComposition(session, queryContext, graph.declarationId)
    requireNotNull(selected) { "Graph is not in the requested parent path" }
    return selected.composition
  }

  internal fun graphComposition(
    plan: GraphQueryPlan,
    graph: KaGraphDeclaration = plan.structure.queryContext.graphContext.graph,
  ): GraphComposition {
    val selected = selectedGraphComposition(plan.structure, graph.declarationId)
    requireNotNull(selected) { "Graph is not in the requested parent path" }
    return selected.composition
  }

  private fun selectedGraphComposition(
    structure: GraphQueryStructure,
    ownerId: GraphDeclarationId,
  ): SelectedGraphComposition? {
    return structure.compositionsByOwner[ownerId]
  }

  private fun selectedGraphComposition(
    session: BindingResolutionSession,
    queryContext: GraphQueryContext,
    ownerId: GraphDeclarationId,
  ): SelectedGraphComposition? {
    val context = queryContext.graphContext
    if (ownerId !in context.graphIds) return null
    val graphIndex = context.chain.indexOfFirst { graph -> graph.declarationId == ownerId }
    check(graphIndex >= 0) { "Graph is not in the requested parent path" }
    return selectedGraphComposition(
      session,
      context.chain.subList(graphIndex, context.chain.size),
      queryContext.graphModule,
      queryContext.resolutionScope,
    )
  }

  private fun selectedGraphComposition(
    session: BindingResolutionSession,
    chain: List<KaGraphDeclaration>,
    module: KaModule,
    resolutionScope: DeclarationResolutionScope,
  ): SelectedGraphComposition {
    val graphPath =
      GraphPath(
        chain.mapIndexed { index, graph ->
          checkCanceledEvery(index)
          graph.declarationId
        },
      )
    return session.graphComposition(graphPath, module) {
      val graph = chain.first()
      val selection = contributionSelection(chain, module, resolutionScope)
      val typeKeys = LinkedHashSet(graph.supertypeKeys)
      val declarations = LinkedHashSet(graph.supertypeDeclarations)
      val creations = LinkedHashSet(graph.extensionCreations)
      val factories = ArrayList(graph.extensionFactories)
      val implicitCreators = ArrayList(graph.implicitExtensionCreators)
      val memberOwners = LinkedHashSet(graph.injectedMemberOwnerIds)
      val selectedContributions = mutableListOf<ContributionEntry>()
      val contributionIds = linkedSetOf<GraphReference>()
      val selectedBindings =
        java.util.Collections.newSetFromMap(IdentityHashMap<KaBinding, Boolean>())
      val bindingIdentities = hashSetOf<Any>()
      val accessors = mutableListOf<ConsumerEntry>()
      val accessorIdentities = hashSetOf<Any>()
      var supersededDeclarations: MutableSet<SourcePointerIdentity>? = null

      fun addMemberOverrides(overrides: List<GraphMemberOverride>) {
        if (overrides.isEmpty()) {
          return
        }
        val identities =
          supersededDeclarations
            ?: HashSet<SourcePointerIdentity>().also {
              supersededDeclarations = it
            }
        for (memberOverride in overrides) {
          ProgressManager.checkCanceled()
          val declaration = memberOverride.declaration
          if (
            !isVisibleFrom(
              declaration.pointer,
              declaration.sourceIdentity,
              null,
              module,
              resolutionScope,
            )
          ) {
            continue
          }
          // A fake override can still point at the concrete declaration itself.
          val supersedesItself = !memberOverride.isAbstract && !memberOverride.isLifecycleCallback
          if (supersedesItself) {
            declaration.sourceIdentity?.let(identities::add)
          }
          // Abstract overrides retain their own request with its narrowed type and qualifiers.
          for (overridden in memberOverride.overriddenDeclarations) {
            overridden.sourceIdentity?.let(identities::add)
          }
        }
      }

      fun addAccessor(consumer: ConsumerEntry) {
        if (consumer.graphRequestKind == null) return
        val source = consumer.sourceIdentity
        val identity =
          if (source == null) consumer
          else
            GraphAccessorIdentity(
              source,
              consumer.contextKey,
              consumer.graphRequestKind,
              consumer.injectedMemberSourceIdentity,
              consumer.isOptional,
              consumer.isSuspend,
            )
        if (accessorIdentities.add(identity)) accessors += consumer
      }

      for ((index, consumer = value) in
        lookups.accessorsByGraph[graph.declarationId].orEmpty().withIndex()) {
        checkCanceledEvery(index)
        if (consumer.graphContribution == null) addAccessor(consumer)
      }
      addMemberOverrides(graph.memberOverrides)
      for (candidate in graph.contributedInterfaces) {
        ProgressManager.checkCanceled()
        val reference = candidate.contribution.declarationId ?: continue
        if (reference !in selection.declarationIds) continue
        // A written supertype remains present even when its implicit contribution is removed.
        // Its ordinary extraction also supplies the members, so do not materialize them twice.
        if (reference in graph.supertypeDeclarations) continue
        contributionIds += reference
        selectedContributions += candidate.contribution
        typeKeys += candidate.supertypeKeys
        declarations += candidate.supertypeDeclarations
        creations += candidate.extensionCreations
        factories += candidate.extensionFactories
        implicitCreators += candidate.implicitExtensionCreators
        memberOwners += candidate.injectedMemberOwnerIds
        addMemberOverrides(candidate.memberOverrides)
        for ((bindingIndex = index, binding = value) in candidate.bindings.withIndex()) {
          checkCanceledEvery(bindingIndex)
          if (hasWrittenBinding(binding, graph)) continue
          val source = bindingSourceIdentity(binding)
          val identity =
            if (source == null) binding
            else
              BindingResolutionIdentity(
                source,
                binding.javaClass,
                binding.contextualTypeKey,
                binding.dependencies,
              )
          if (bindingIdentities.add(identity)) selectedBindings += binding
        }
        for ((consumerIndex = index, consumer = value) in candidate.consumers.withIndex()) {
          checkCanceledEvery(consumerIndex)
          addAccessor(consumer)
        }
      }
      val supersededRequests = supersededDeclarations.orEmpty()
      if (supersededRequests.isNotEmpty()) {
        accessors.removeAll { isSupersededGraphRequest(it, supersededRequests) }
      }
      SelectedGraphComposition(
        GraphComposition(
          typeKeys.toSet(),
          declarations.toSet(),
          creations.toSet(),
          factories.toList(),
          selectedContributions.toList(),
          accessors.toList(),
          memberOwners.toSet(),
          implicitCreators.toList(),
        ),
        selection,
        contributionIds.toSet(),
        selectedBindings.toSet(),
        supersededRequests.toSet(),
      )
    }
  }

  private fun hasWrittenBinding(binding: KaBinding, graph: KaGraphDeclaration): Boolean {
    val source = bindingSourceIdentity(binding) ?: return false
    val specialization =
      SpecializedBindingIdentity(graph.declarationId, source, binding.javaClass, binding.typeKey)
    if (specialization in lookups.specializedBindingIdentities) return true
    val declaration = BindingDeclarationIdentity(source, binding.javaClass, binding.typeKey)
    return lookups.unownedBindingDeclarations[declaration].orEmpty().any { raw ->
      val owner = raw.containerId ?: return@any false
      val reference = GraphReference(owner, raw.pointer.virtualFile)
      reference in graph.supertypeDeclarations || reference in graph.selfReferences
    }
  }

  private fun contributionSelection(
    chain: List<KaGraphDeclaration>,
    module: KaModule,
    resolutionScope: DeclarationResolutionScope,
  ): ContributionSelection {
    var excludeIndex = 0
    val excludes = buildSet {
      for (graph in chain) {
        checkCanceledEvery(excludeIndex++)
        for (excluded in graph.excludes) {
          checkCanceledEvery(excludeIndex++)
          add(excluded)
        }
      }
    }
    return selectContributions(
      chain.first().scopeKeys,
      excludes,
      module,
      resolutionScope,
    )
  }

  private fun selectContributions(
    scopes: Set<ClassId>,
    excludes: Set<ClassId>,
    module: KaModule,
    resolutionScope: DeclarationResolutionScope,
  ): ContributionSelection {
    val candidates =
      contributionsForScopes(scopes).filterIndexed { index, contribution ->
        checkCanceledEvery(index)
        isVisibleFrom(
          contribution.pointer,
          contribution.sourceIdentity,
          contribution.hintAvailability,
          module,
          resolutionScope,
        )
      }
    val byId = linkedMapOf<ClassId?, MutableList<ContributionEntry>>()
    for ((index, candidate = value) in candidates.withIndex()) {
      checkCanceledEvery(index)
      byId.getOrPut(candidate.classId, ::mutableListOf) += candidate
    }
    val presentIds = mutableSetOf<ClassId>()
    for ((index, classId = value) in byId.keys.withIndex()) {
      checkCanceledEvery(index)
      classId?.let(presentIds::add)
    }
    val originToIds = mutableMapOf<ClassId, MutableSet<ClassId>>()
    val nestedContributions = mutableMapOf<ClassId, MutableSet<ClassId>>()
    for ((index, contribution = value) in candidates.withIndex()) {
      checkCanceledEvery(index)
      val contributionId = contribution.classId ?: continue
      for (origin in contribution.originClassIds) {
        originToIds.getOrPut(origin, ::mutableSetOf) += contributionId
      }
      contribution.graphExtension?.let { child ->
        nestedContributions.getOrPut(child.classId, ::mutableSetOf) += contributionId
      }
    }
    val plan =
      computeMergePlan(
        presentIds = presentIds,
        excluded = excludes,
        originToIds = originToIds,
        // An extension factory can live outside its graph's declaration.
        nestedChildrenOf = { nestedContributions[it].orEmpty() },
        ensureActive = ProgressManager::checkCanceled,
        replacesOf = { id ->
          buildSet {
            for ((index, contribution = value) in byId[id].orEmpty().withIndex()) {
              checkCanceledEvery(index)
              for ([scope, targets] in contribution.replacementsByScope) {
                if (scope in scopes) {
                  addAll(targets)
                }
              }
            }
          }
        },
      )
    val selected = candidates.filterIndexed { index, contribution ->
      checkCanceledEvery(index)
      contribution.classId !in plan.removed
    }
    val declarationIds = mutableSetOf<GraphReference>()
    for ((index, contribution = value) in selected.withIndex()) {
      checkCanceledEvery(index)
      contribution.declarationId?.let(declarationIds::add)
    }
    return ContributionSelection(
      selected.toList(),
      declarationIds.toSet(),
      plan.removed.toSet(),
    )
  }

  /** The extension graphs created by [graph]'s accessors. */
  fun extensionsOf(graph: KaGraphDeclaration): List<KaGraphDeclaration> {
    if (graph.extensionCreations.isEmpty()) return emptyList()
    return buildList {
      for ((candidateIndex = index, candidate = value) in graphs.withIndex()) {
        checkCanceledEvery(candidateIndex)
        if (!candidate.isExtension) continue
        for ((referenceIndex = index, reference = value) in candidate.selfReferences.withIndex()) {
          checkCanceledEvery(referenceIndex)
          if (reference in graph.extensionCreations) {
            add(candidate)
            break
          }
        }
      }
    }
  }

  internal fun extensionsOf(
    session: BindingResolutionSession,
    queryContext: GraphQueryContext,
  ): List<KaGraphDeclaration> {
    return extensionsOf(queryContext, graphComposition(session, queryContext))
  }

  internal fun extensionsOf(plan: GraphQueryPlan): List<KaGraphDeclaration> {
    val queryContext = plan.structure.queryContext
    return extensionsOf(queryContext, graphComposition(plan))
  }

  private fun extensionsOf(
    queryContext: GraphQueryContext,
    composition: GraphComposition,
  ): List<KaGraphDeclaration> {
    val context = queryContext.graphContext
    val result = linkedSetOf<KaGraphDeclaration>()
    for ((referenceIndex = index, reference = value) in
      composition.extensionCreations.withIndex()) {
      checkCanceledEvery(referenceIndex)
      for ((candidateIndex = index, candidate = value) in
        lookups.graphsByReference[reference].orEmpty().withIndex()) {
        checkCanceledEvery(candidateIndex)
        if (!candidate.isExtension || candidate.declarationId in context.graphIds) continue
        if (
          !isVisibleFrom(
            candidate.pointer,
            candidate.sourceIdentity,
            null,
            queryContext.graphModule,
            queryContext.resolutionScope,
          )
        )
          continue
        result += candidate
      }
    }
    return result.toList()
  }

  internal fun contextsFor(
    session: BindingResolutionSession,
    graph: KaGraphDeclaration,
  ): List<GraphContext> {
    return session.cachedContextsFor(graph) { buildContexts(session, graph) }
  }

  /** The compilation that merges contributions owns visibility for the entire path. */
  private fun graphResolutionView(
    session: BindingResolutionSession,
    root: KaGraphDeclaration,
    dynamicGraph: DynamicGraphCall?,
  ): ResolutionModuleView? {
    return if (dynamicGraph == null) {
      session.resolutionViewFor(root.sourceIdentity, root.pointer)
    } else {
      session.resolutionViewFor(dynamicGraph.sourceIdentity, dynamicGraph.pointer)
    }
  }

  internal fun queryContext(
    session: BindingResolutionSession,
    context: GraphContext,
  ): GraphQueryContext? {
    session.plannedQuery(context)?.let {
      return it.queryContext
    }
    val view = graphResolutionView(session, context.rootGraph, context.dynamicGraph) ?: return null
    val aggregateSelection =
      selectContributions(
        context.scopes,
        context.excludes,
        view.module,
        view.resolutionScope,
      )
    val containers = containersFor(context, view.module, view.resolutionScope, aggregateSelection)
    val queryContext = GraphQueryContext(context, view.module, view.resolutionScope, containers)
    val planned = BindingResolutionSession.PlannedGraphQuery(queryContext, aggregateSelection)
    ProgressManager.checkCanceled()
    return session.plannedQuery(context) { planned }.queryContext
  }

  /** Builds one validation plan. The owning session caches it after construction succeeds. */
  internal fun createValidationPlan(
    session: BindingResolutionSession,
    queryContext: GraphQueryContext,
  ): GraphQueryPlan {
    val published = session.plannedQuery(queryContext.graphContext)
    if (published == null || published.queryContext !== queryContext) {
      return createGraphQueryPlan(session, queryContext, includeIncompatibleScopes = true)
    }
    val structure = structureFor(session, published)
    return createGraphQueryPlan(structure, includeIncompatibleScopes = true)
  }

  private fun editorPlan(
    session: BindingResolutionSession,
    queryContext: GraphQueryContext,
  ): GraphQueryPlan {
    val published = session.plannedQuery(queryContext.graphContext)
    if (published == null || published.queryContext !== queryContext) {
      return createGraphQueryPlan(session, queryContext, includeIncompatibleScopes = false)
    }
    published.editorPlan?.let {
      return it
    }
    val structure = structureFor(session, published)
    val computed = createGraphQueryPlan(structure, includeIncompatibleScopes = false)
    ProgressManager.checkCanceled()
    published.editorPlan = computed
    return computed
  }

  private fun structureFor(
    session: BindingResolutionSession,
    queryContext: GraphQueryContext,
  ): GraphQueryStructure {
    val published = session.plannedQuery(queryContext.graphContext)
    if (published?.queryContext === queryContext) return structureFor(session, published)
    return createGraphQueryStructure(session, queryContext, aggregateSelection(queryContext))
  }

  private fun structureFor(
    session: BindingResolutionSession,
    published: BindingResolutionSession.PlannedGraphQuery,
  ): GraphQueryStructure {
    published.structure?.let {
      return it
    }
    val computed =
      createGraphQueryStructure(session, published.queryContext, published.aggregateSelection)
    ProgressManager.checkCanceled()
    published.structure = computed
    return computed
  }

  private fun aggregateSelection(queryContext: GraphQueryContext): ContributionSelection {
    val context = queryContext.graphContext
    return selectContributions(
      context.scopes,
      context.excludes,
      queryContext.graphModule,
      queryContext.resolutionScope,
    )
  }

  private fun createGraphQueryPlan(
    session: BindingResolutionSession,
    queryContext: GraphQueryContext,
    includeIncompatibleScopes: Boolean,
  ): GraphQueryPlan {
    val aggregateSelection = aggregateSelection(queryContext)
    return createGraphQueryPlan(
      session,
      queryContext,
      aggregateSelection,
      includeIncompatibleScopes,
    )
  }

  private fun createGraphQueryPlan(
    session: BindingResolutionSession,
    queryContext: GraphQueryContext,
    aggregateSelection: ContributionSelection,
    includeIncompatibleScopes: Boolean,
  ): GraphQueryPlan {
    val structure = createGraphQueryStructure(session, queryContext, aggregateSelection)
    return createGraphQueryPlan(structure, includeIncompatibleScopes)
  }

  private fun createGraphQueryPlan(
    structure: GraphQueryStructure,
    includeIncompatibleScopes: Boolean,
  ): GraphQueryPlan {
    val pruning = contributionPruning(structure, includeIncompatibleScopes)
    ProgressManager.checkCanceled()
    return GraphQueryPlan(this, structure, pruning, includeIncompatibleScopes)
  }

  private fun createGraphQueryStructure(
    session: BindingResolutionSession,
    queryContext: GraphQueryContext,
    aggregateSelection: ContributionSelection,
  ): GraphQueryStructure {
    val context = queryContext.graphContext
    val compositionsByOwner =
      LinkedHashMap<GraphDeclarationId, SelectedGraphComposition>(context.chain.size)
    for ((graphIndex = index, graph = value) in context.chain.withIndex()) {
      checkCanceledEvery(graphIndex)
      compositionsByOwner[graph.declarationId] =
        selectedGraphComposition(
          session,
          context.chain.subList(graphIndex, context.chain.size),
          queryContext.graphModule,
          queryContext.resolutionScope,
        )
    }

    val currentOwner = context.graph
    val currentSelection = checkNotNull(compositionsByOwner[currentOwner.declarationId]).selection
    val ownContainers = buildOwnContainers(queryContext, currentOwner, currentSelection)
    val nearestInputOwners = buildNearestFactoryInputOwners(context)
    ProgressManager.checkCanceled()
    return GraphQueryStructure(
      session,
      queryContext,
      aggregateSelection,
      compositionsByOwner.toMap(),
      ownContainers,
      nearestInputOwners,
    )
  }

  private fun buildNearestFactoryInputOwners(context: GraphContext): NearestFactoryInputOwners {
    val dependencyOwners = mutableMapOf<KaTypeKey, GraphDeclarationId>()
    val containerOwners = mutableMapOf<KaTypeKey, GraphDeclarationId>()
    for ((graphIndex = index, graph = value) in context.chain.withIndex()) {
      checkCanceledEvery(graphIndex)
      for ((keyIndex = index, key = value) in graph.includedDependencies.withIndex()) {
        checkCanceledEvery(keyIndex)
        dependencyOwners.putIfAbsent(key, graph.declarationId)
      }
      for ((keyIndex = index, key = value) in graph.includedBindingContainers.withIndex()) {
        checkCanceledEvery(keyIndex)
        containerOwners.putIfAbsent(key, graph.declarationId)
      }
    }
    return NearestFactoryInputOwners(dependencyOwners.toMap(), containerOwners.toMap())
  }

  /** Follow just the requested declarations when a pinned path survives an index rebuild. */
  internal fun findContext(
    session: BindingResolutionSession,
    path: GraphPath,
  ): GraphContext? {
    val first = path.segments.firstOrNull() ?: return null

    // Each graph appears in its own ancestor lookup even when it has no file.
    val candidates =
      first.file?.let(::graphEntriesInFile) ?: lookups.graphsByReachableAncestor[first].orEmpty()

    for ((index, graph = value) in candidates.withIndex()) {
      checkCanceledEvery(index)
      if (graph.declarationId != first) {
        continue
      }

      if (session.hasComputedContextsFor(graph)) {
        for ((contextIndex = index, context = value) in session.contextsFor(graph).withIndex()) {
          checkCanceledEvery(contextIndex)
          if (context.path == path) {
            return context
          }
        }

        continue
      }

      val chain = buildChains(session, graph, setOf(graph), path).firstOrNull() ?: continue
      return buildContext(session, chain.graphs, chain.dynamicGraph)
    }

    return null
  }

  /** A path identifies one child when every declaration in the chain has a class ID. */
  internal fun extensionContextsOf(
    session: BindingResolutionSession,
    parent: GraphContext,
  ): List<GraphContext> {
    val queryContext = queryContext(session, parent) ?: return emptyList()
    val hasExactParentPath = parent.chain.all { it.classId != null }

    return buildList {
      for ((extensionIndex = index, extension = value) in
        extensionsOf(session, queryContext).withIndex()) {
        checkCanceledEvery(extensionIndex)
        if (hasExactParentPath && extension.classId != null) {
          val segments = listOf(extension.declarationId) + parent.path.segments
          session.findContext(parent.path.copy(segments = segments))?.let(::add)
          continue
        }

        // Local declarations in the same file share a path. Match their actual declarations.
        for ((contextIndex = index, child = value) in session.contextsFor(extension).withIndex()) {
          checkCanceledEvery(contextIndex)
          if (
            child.chain.drop(1) == parent.chain && child.dynamicGraph?.id == parent.dynamicGraph?.id
          ) {
            add(child)
          }
        }
      }
    }
  }

  internal fun contributionsFor(
    session: BindingResolutionSession,
    queryContext: GraphQueryContext,
  ): List<ContributionEntry> {
    val plan = editorPlan(session, queryContext)
    val context = queryContext.graphContext
    val removedOrigins = plan.pruning.removedOrigins
    return contributionsForScopes(context.graph.scopeKeys).filter {
      it.classId !in context.excludes &&
        it.classId !in removedOrigins &&
        isVisibleFrom(it, queryContext)
    }
  }

  internal fun inheritedContributionsFor(
    session: BindingResolutionSession,
    queryContext: GraphQueryContext,
  ): List<ContributionEntry> {
    val plan = editorPlan(session, queryContext)
    val context = queryContext.graphContext
    val inheritedScopes = context.scopes - context.graph.scopeKeys
    val removedOrigins = plan.pruning.removedOrigins
    return contributionsForScopes(inheritedScopes).filter {
      it.classId !in context.excludes &&
        it.classId !in removedOrigins &&
        it.scopeKeys.none(context.graph.scopeKeys::contains) &&
        isVisibleFrom(it, queryContext)
    }
  }

  /** Each parent edge must be visible to the same caller as the rest of the chain. */
  private class GraphChain(
    val graphs: List<KaGraphDeclaration>,
    val dynamicGraph: DynamicGraphCall?,
  )

  private fun buildContexts(
    session: BindingResolutionSession,
    graph: KaGraphDeclaration,
  ): List<GraphContext> {
    val chains = buildChains(session, graph, visited = setOf(graph))
    return chains
      .mapIndexed { index, chain ->
        checkCanceledEvery(index)
        session.reuseExactContext(buildContext(session, chain.graphs, chain.dynamicGraph))
      }
      .toList()
  }

  /** Match the exact root declaration even when two modules declare the same class name. */
  private fun dynamicGraphsFor(root: KaGraphDeclaration): List<DynamicGraphCall> {
    val classId = root.classId ?: return emptyList()
    val reference = GraphReference(classId, root.pointer.virtualFile)
    return lookups.dynamicGraphsByTarget[reference].orEmpty()
  }

  /** A contributed factory is a candidate until the root's compilation selects it. */
  private fun potentialParentsOf(
    graph: KaGraphDeclaration,
    visited: Set<KaGraphDeclaration>,
  ): Set<KaGraphDeclaration> {
    if (!graph.isExtension) {
      return emptySet()
    }

    val parents = linkedSetOf<KaGraphDeclaration>()
    for ((referenceIndex = index, reference = value) in graph.selfReferences.withIndex()) {
      checkCanceledEvery(referenceIndex)
      for ((candidateIndex = index, candidate = value) in
        lookups.potentialParentsByReference[reference].orEmpty().withIndex()) {
        checkCanceledEvery(candidateIndex)
        if (candidate !in visited) {
          parents += candidate
        }
      }
    }

    return parents
  }

  /** Check the selected parent surface in the module that will create the extension. */
  private fun canCreateExtension(
    session: BindingResolutionSession,
    parentChain: List<KaGraphDeclaration>,
    dynamicGraph: DynamicGraphCall?,
    extension: KaGraphDeclaration,
  ): Boolean {
    val view = graphResolutionView(session, parentChain.last(), dynamicGraph) ?: return false
    val visible =
      isVisibleFrom(
        extension.pointer,
        extension.sourceIdentity,
        null,
        view.module,
        view.resolutionScope,
      )
    if (!visible) {
      return false
    }

    val parent = selectedGraphComposition(session, parentChain, view.module, view.resolutionScope)
    return parent.composition.extensionCreations.any(extension.selfReferences::contains)
  }

  /** Start each dynamic variant at the root so its caller decides every edge below it. */
  private fun buildChains(
    session: BindingResolutionSession,
    graph: KaGraphDeclaration,
    visited: Set<KaGraphDeclaration>,
    path: GraphPath? = null,
  ): Sequence<GraphChain> = sequence {
    // Each visited declaration accounts for one path segment.
    val parentId = path?.segments?.getOrNull(visited.size)
    val atRequestedRoot = path != null && parentId == null

    // Probe all parents at the requested root to rule out a truncated extension path.
    val parentPath = path.takeUnless { atRequestedRoot }
    var hasParent = false

    for (parent in potentialParentsOf(graph, visited)) {
      ProgressManager.checkCanceled()
      if (parentId != null && parent.declarationId != parentId) {
        continue
      }

      val parentChains = buildChains(session, parent, visited + parent, parentPath)

      for ((index, chain = value) in parentChains.withIndex()) {
        checkCanceledEvery(index)
        if (!canCreateExtension(session, chain.graphs, chain.dynamicGraph, graph)) {
          continue
        }

        if (atRequestedRoot) {
          return@sequence
        }

        hasParent = true
        yield(GraphChain(listOf(graph) + chain.graphs, chain.dynamicGraph))
      }
    }

    if (hasParent || parentId != null) {
      return@sequence
    }

    // An extension without a visible parent still has a standalone context.
    val root = listOf(graph)
    if (path?.dynamicGraphId == null) {
      yield(GraphChain(root, dynamicGraph = null))
    }

    for ((index, dynamicGraph = value) in dynamicGraphsFor(graph).withIndex()) {
      checkCanceledEvery(index)
      if (path == null || path.dynamicGraphId == dynamicGraph.id) {
        yield(GraphChain(root, dynamicGraph))
      }
    }
  }

  private fun buildContext(
    session: BindingResolutionSession,
    chain: List<KaGraphDeclaration>,
    dynamicGraph: DynamicGraphCall?,
  ): GraphContext {
    fun <T> collectFromChain(values: (KaGraphDeclaration) -> Iterable<T>): Set<T> {
      var workIndex = 0
      return buildSet {
        for (graph in chain) {
          checkCanceledEvery(workIndex++)
          for (value in values(graph)) {
            checkCanceledEvery(workIndex++)
            add(value)
          }
        }
      }
    }

    val scopes = collectFromChain { it.scopeKeys }
    val excludes = collectFromChain { it.excludes }
    // Supertype members merge into the graph, so their classes gate membership like the graph
    val graphClassIds = collectFromChain { it.selfIds + it.supertypeIds }
    val implicitInputs = implicitExtensionInputs(session, chain)
    var containerIndex = 0
    val includedBindingContainers = buildSet {
      for (graph in chain) {
        checkCanceledEvery(containerIndex++)
        for (container in graph.includedBindingContainers) {
          checkCanceledEvery(containerIndex++)
          add(container)
        }
      }
      for (container in implicitInputs.includedBindingContainers) {
        checkCanceledEvery(containerIndex++)
        add(container)
      }
      for (container in dynamicGraph?.containerKeys.orEmpty()) {
        checkCanceledEvery(containerIndex++)
        add(container)
      }
    }
    val includedDependencies =
      collectFromChain { it.includedDependencies } + implicitInputs.includedDependencies
    val graphIds = buildSet {
      for ((index, graph = value) in chain.withIndex()) {
        checkCanceledEvery(index)
        add(graph.declarationId)
      }
    }
    val daggerAnvilInteropEnabled =
      if (dynamicGraph == null) {
        chain.last().daggerAnvilInteropEnabled
      } else {
        session
          .resolutionViewFor(dynamicGraph.sourceIdentity, dynamicGraph.pointer)
          ?.daggerAnvilInteropEnabled ?: chain.last().daggerAnvilInteropEnabled
      }
    return GraphContext(
      chain = chain,
      scopes = scopes,
      scopingAnnotations = collectFromChain { it.scopingAnnotations },
      excludes = excludes,
      includedBindingContainers = includedBindingContainers,
      includedDependencies = includedDependencies,
      injectedMemberOwnerIds = collectFromChain { it.injectedMemberOwnerIds },
      daggerAnvilInteropEnabled = daggerAnvilInteropEnabled,
      graphIds = graphIds,
      graphClassIds = graphClassIds,
      dynamicGraph = dynamicGraph,
      implicitExtensionInputs = implicitInputs.inputSources,
    )
  }

  /** The inputs that implicit creators on each parent in [chain] supply to the graph below it. */
  private class ImplicitExtensionInputs(
    val includedBindingContainers: Set<KaTypeKey>,
    val includedDependencies: Set<KaTypeKey>,
    val inputSources: Set<ImplicitCreatorInput>,
  )

  /**
   * Collects the inputs of implicit extension creators along [chain]. A creator only applies when
   * its parent is the next graph in the chain, because another parent can create the same extension
   * with different inputs.
   */
  private fun implicitExtensionInputs(
    session: BindingResolutionSession,
    chain: List<KaGraphDeclaration>,
  ): ImplicitExtensionInputs {
    val containers = mutableSetOf<KaTypeKey>()
    val dependencies = mutableSetOf<KaTypeKey>()
    val inputSources = mutableSetOf<ImplicitCreatorInput>()
    for (index in 0 until chain.size - 1) {
      ProgressManager.checkCanceled()
      val parent = chain[index + 1]
      val hasWrittenCreators = parent.implicitExtensionCreators.isNotEmpty()
      val hasContributedCreators =
        parent.contributedInterfaces.any { it.implicitExtensionCreators.isNotEmpty() }
      if (!hasWrittenCreators && !hasContributedCreators) {
        continue
      }

      val parentChain = chain.subList(index + 1, chain.size)
      val root = parentChain.last()
      val view = session.resolutionViewFor(root.sourceIdentity, root.pointer) ?: continue
      val composition =
        selectedGraphComposition(session, parentChain, view.module, view.resolutionScope)
          .composition
      val child = chain[index]
      for (creator in composition.implicitExtensionCreators) {
        ProgressManager.checkCanceled()
        if (creator.extension !in child.selfReferences) {
          continue
        }

        containers += creator.includedBindingContainers
        dependencies += creator.includedDependencies
        inputSources += creator.inputSources
      }
    }
    return ImplicitExtensionInputs(containers, dependencies, inputSources)
  }

  private fun containersFor(
    context: GraphContext,
    useSiteModule: KaModule,
    resolutionScope: DeclarationResolutionScope,
    aggregateSelection: ContributionSelection,
  ): Set<ClassId> {
    // Containers are declared on the graphs, contributed into scope, or transitively included.
    val containerRoots = hashSetOf<ClassId>()
    for ((graphIndex = index, graph = value) in context.chain.withIndex()) {
      checkCanceledEvery(graphIndex)
      containerRoots += graph.bindingContainers
    }
    for ((containerKeyIndex = index, containerKey = value) in
      context.includedBindingContainers.withIndex()) {
      checkCanceledEvery(containerKeyIndex)
      val containerId = containerKey.type.classId ?: continue
      for ((containerIndex = index, container = value) in
        visibleContainers(containerId, useSiteModule, resolutionScope).withIndex()) {
        checkCanceledEvery(containerIndex)
        for ((includeIndex = index, included = value) in container.includes.withIndex()) {
          checkCanceledEvery(includeIndex)
          containerRoots += included
        }
      }
    }
    for ((index, contribution = value) in aggregateSelection.entries.withIndex()) {
      checkCanceledEvery(index)
      val classId = contribution.classId ?: continue
      if (classId in lookups.containersById) containerRoots += classId
    }

    return resolveContainerClosure(containerRoots, useSiteModule, resolutionScope)
  }

  internal fun graphOwnContainers(
    session: BindingResolutionSession,
    graph: KaGraphDeclaration,
    queryContext: GraphQueryContext,
  ): Set<ClassId> = graphOwnContainers(graph, structureFor(session, queryContext))

  internal fun graphOwnContainers(
    graph: KaGraphDeclaration,
    plan: GraphQueryPlan,
  ): Set<ClassId> = graphOwnContainers(graph, plan.structure)

  private fun graphOwnContainers(
    graph: KaGraphDeclaration,
    structure: GraphQueryStructure,
  ): Set<ClassId> {
    val ownerId = graph.declarationId
    val queryContext = structure.queryContext
    val context = queryContext.graphContext
    require(ownerId in context.graphIds) { "Graph is not in the requested parent path" }
    if (ownerId == context.graph.declarationId) return structure.currentOwnerOwnContainers

    val owner = context.chain.first { candidate -> candidate.declarationId == ownerId }
    val selection = checkNotNull(structure.compositionsByOwner[ownerId]).selection
    return buildOwnContainers(queryContext, owner, selection)
  }

  private fun buildOwnContainers(
    queryContext: GraphQueryContext,
    owner: KaGraphDeclaration,
    selection: ContributionSelection,
  ): Set<ClassId> {
    val context = queryContext.graphContext
    val roots = hashSetOf<ClassId>()
    roots += owner.bindingContainers
    for ((index, containerKey = value) in owner.includedBindingContainers.withIndex()) {
      checkCanceledEvery(index)
      containerKey.type.classId?.let(roots::add)
    }
    if (owner.declarationId == context.rootGraph.declarationId) {
      for ((index, containerKey = value) in
        context.dynamicGraph?.containerKeys.orEmpty().withIndex()) {
        checkCanceledEvery(index)
        containerKey.type.classId?.let(roots::add)
      }
    }
    for ((index, contribution = value) in selection.entries.withIndex()) {
      checkCanceledEvery(index)
      val classId = contribution.classId ?: continue
      if (classId in lookups.containersById) roots += classId
    }
    return resolveContainerClosure(roots, queryContext.graphModule, queryContext.resolutionScope)
  }

  internal fun isBindingOwnedByCurrentGraph(
    session: BindingResolutionSession,
    binding: KaBinding,
    queryContext: GraphQueryContext,
  ): Boolean = isBindingOwnedByCurrentGraph(binding, structureFor(session, queryContext))

  internal fun isBindingOwnedByCurrentGraph(
    binding: KaBinding,
    plan: GraphQueryPlan,
  ): Boolean = isBindingOwnedByCurrentGraph(binding, plan.structure)

  private fun isBindingOwnedByCurrentGraph(
    binding: KaBinding,
    structure: GraphQueryStructure,
  ): Boolean = isBindingOwnedByGraph(binding, structure.queryContext.graphContext.graph, structure)

  /** Checks declaration and aggregation ownership at one graph in the selected parent path. */
  internal fun isBindingOwnedByGraph(
    binding: KaBinding,
    graph: KaGraphDeclaration,
    plan: GraphQueryPlan,
  ): Boolean = isBindingOwnedByGraph(binding, graph, plan.structure)

  private fun isBindingOwnedByGraph(
    binding: KaBinding,
    graph: KaGraphDeclaration,
    structure: GraphQueryStructure,
  ): Boolean {
    // An included accessor belongs to the graph whose factory includes the dependency.
    if (binding is KaBinding.GraphDependency) {
      return binding.ownerKey in graph.includedDependencies
    }

    val queryContext = structure.queryContext
    val context = queryContext.graphContext
    val ownerGraphId = binding.ownerGraphId
    if (ownerGraphId != null) {
      if (binding is KaBinding.BoundInstance) {
        return isFactoryInputOwnedBy(binding, graph.declarationId)
      }
      return ownerGraphId == graph.declarationId
    }
    val includedContainerKey = binding.includedContainerKey
    if (includedContainerKey != null) {
      if (includedContainerKey in graph.includedBindingContainers) {
        return true
      }
      val isDynamicRoot = graph.declarationId == context.rootGraph.declarationId
      return isDynamicRoot && includedContainerKey in context.dynamicGraph?.containerKeys.orEmpty()
    }

    val containerId = binding.containerId
    if (containerId != null) {
      val composition =
        checkNotNull(selectedGraphComposition(structure, graph.declarationId)).composition
      return containerId in graph.selfIds ||
        composition.supertypeDeclarations.any { it.classId == containerId } ||
        containerId in graphOwnContainers(graph, structure)
    }

    if (binding.contributionScopes.isNotEmpty()) {
      return binding.contributionScopes.any { it in graph.scopeKeys }
    }

    return true
  }

  /**
   * Returns true when a hidden declaration blocks lookup of the scoped class for [key]. A private
   * declaration can only replace the inherited instance at its scope owner.
   *
   * [bindingsForKey] leaves these out. A caller that needs every ancestor declaration checks here
   * too.
   */
  internal fun hidesScopedClass(
    key: KaTypeKey,
    ownsScope: Boolean,
    graph: KaGraphDeclaration,
    plan: GraphQueryPlan,
  ): Boolean {
    val candidates = lookups.bindingsByKey[key].orEmpty()

    for ((index, binding = value) in candidates.withIndex()) {
      checkCanceledEvery(index)
      if (!binding.isAncestorDeclaration()) {
        continue
      }

      val rejection =
        bindingCandidateRejection(binding, plan.structure, includeIncompatibleScopes = true)
      val isPrivate = ownsScope && rejection == BindingRejection.PRIVATE_TO_GRAPH
      val isReplaced = rejection == BindingRejection.DYNAMIC_REPLACEMENT
      val isUninherited = isPrivate || isReplaced
      if (isUninherited && isBindingOwnedByGraph(binding, graph, plan)) {
        return true
      }
    }

    return false
  }

  /**
   * Returns the explicit declarations that [plan]'s own graph makes, grouped by key.
   *
   * These are the declarations that can override a binding the graph inherits. They're `@Provides`
   * and `@Binds` declarations, contributed bindings, and `@Provides` graph factory parameters.
   * Multibinding contributions and generic declarations are left out.
   *
   * This reads every exact-key binding in the index, so call it once per graph.
   */
  internal fun ownExplicitDeclarations(plan: GraphQueryPlan): Map<KaTypeKey, List<KaBinding>> {
    val result = LinkedHashMap<KaTypeKey, MutableList<KaBinding>>()
    var workIndex = 0

    lookups.bindingsByKey.forEach { key, candidates ->
      for (binding in candidates) {
        checkCanceledEvery(workIndex++)
        if (!binding.isDirectGraphDeclaration()) {
          continue
        }

        val isOwnDeclaration = isBindingOwnedByCurrentGraph(binding, plan.structure)
        if (isOwnDeclaration && isBindingInContext(binding, plan)) {
          result.getOrPut(key, ::mutableListOf) += binding
        }
      }
    }

    return result
  }

  internal fun hasPrivateAncestorBinding(
    session: BindingResolutionSession,
    key: KaTypeKey,
    queryContext: GraphQueryContext,
  ): Boolean {
    return hasPrivateAncestorBinding(session, key, structureFor(session, queryContext))
  }

  private fun hasPrivateAncestorBinding(
    session: BindingResolutionSession,
    key: KaTypeKey,
    structure: GraphQueryStructure,
  ): Boolean {
    val candidates = lookups.bindingsByKey[key].orEmpty()
    val hasPrivateCandidate =
      candidates.withIndex().any { (index, binding = value) ->
        checkCanceledEvery(index)
        binding.isGraphPrivate
      }
    if (!hasPrivateCandidate) {
      return false
    }

    val context = structure.queryContext.graphContext
    val chain = context.chain
    for (ancestorIndex in 1 until chain.size) {
      checkCanceledEvery(ancestorIndex - 1)
      val ancestorSegments = ArrayList<GraphDeclarationId>(chain.size - ancestorIndex)
      for (chainIndex in ancestorIndex until chain.size) {
        checkCanceledEvery(chainIndex - ancestorIndex)
        ancestorSegments += chain[chainIndex].declarationId
      }
      val ancestorPath =
        GraphPath(
          ancestorSegments,
          context.dynamicGraph?.id,
        )
      val ancestorContext = session.findContext(ancestorPath) ?: continue
      val ancestorQueryContext = queryContext(session, ancestorContext) ?: continue
      val ancestorStructure = structureFor(session, ancestorQueryContext)
      for ((candidateIndex = index, binding = value) in candidates.withIndex()) {
        checkCanceledEvery(candidateIndex)
        if (
          binding.isGraphPrivate &&
            isBindingCandidateInContext(
              binding,
              ancestorStructure,
              includeIncompatibleScopes = true,
            )
        ) {
          return true
        }
      }
    }
    return false
  }

  private fun resolveContainerClosure(
    containerRoots: Set<ClassId>,
    useSiteModule: KaModule,
    resolutionScope: DeclarationResolutionScope,
  ): Set<ClassId> {
    val containers = hashSetOf<ClassId>()
    val visitedDeclarations = hashSetOf<GraphReference>()
    val queue = ArrayDeque(containerRoots)
    var workIndex = 0
    while (queue.isNotEmpty()) {
      checkCanceledEvery(workIndex++)
      val id = queue.removeFirst()
      containers += id
      for (container in visibleContainers(id, useSiteModule, resolutionScope)) {
        checkCanceledEvery(workIndex++)
        if (!visitedDeclarations.add(container.declarationId)) continue
        for (included in container.includes) {
          checkCanceledEvery(workIndex++)
          queue.add(included)
        }
      }
    }
    return containers.toSet()
  }

  private fun visibleContainers(
    classId: ClassId,
    useSiteModule: KaModule,
    resolutionScope: DeclarationResolutionScope,
  ): List<BindingContainerEntry> {
    return lookups.containersById[classId].orEmpty().filter { container ->
      isVisibleFrom(
        container.pointer,
        container.sourceIdentity,
        null,
        useSiteModule,
        resolutionScope,
      )
    }
  }

  private fun visibleBindingsFor(
    consumer: ConsumerEntry,
    useSiteModule: KaModule?,
    resolutionScope: DeclarationResolutionScope?,
  ): List<KaBinding> {
    return candidateBindingsFor(consumer).filter {
      isVisibleFrom(
        it.pointer,
        bindingSourceIdentity(it),
        it.hintAvailability,
        useSiteModule,
        resolutionScope,
      )
    }
  }

  private fun candidateBindingsFor(consumer: ConsumerEntry): List<KaBinding> {
    val direct =
      lookups.bindingsByKey[consumer.key].orEmpty().withoutDuplicateAssistedFactories(consumer.key)
    val contributions =
      consumer.multibindingId?.let { lookups.contributionsByMultibindingId[it] }.orEmpty()
    return direct + contributions
  }

  internal fun isConsumerInContext(
    session: BindingResolutionSession,
    consumer: ConsumerEntry,
    queryContext: GraphQueryContext,
  ): Boolean = isConsumerInContext(consumer, editorPlan(session, queryContext))

  private fun isConsumerInContext(
    consumer: ConsumerEntry,
    plan: GraphQueryPlan,
  ): Boolean {
    val structure = plan.structure
    val queryContext = structure.queryContext
    if (
      !isVisibleFrom(
        consumer.pointer,
        consumer.sourceIdentity,
        hintAvailability = null,
        useSiteModule = queryContext.graphModule,
        resolutionScope = queryContext.resolutionScope,
      )
    ) {
      return false
    }
    val context = queryContext.graphContext
    if (!isContributedConsumerActive(consumer, structure)) return false
    if (!isSelectedAssistedRequest(consumer, structure)) {
      return false
    }

    val isUnspecializedContainerConsumer = consumer.graphId == null && consumer.containerId != null
    if (isUnspecializedContainerConsumer) {
      if (isSupersededInheritedConsumer(consumer, structure)) return false
    }

    val originClassId = consumer.originClassId
    if (originClassId != null) {
      // Exclusions and replacements remove contributions. Their constructor dependencies remain
      // available while the implementation has a surviving binding.
      val removedContribution =
        originClassId in context.excludes || originClassId in plan.pruning.replacedOrigins
      if (removedContribution && !hasOriginBindingInContext(originClassId, plan)) {
        return false
      }
    }

    val graphId = consumer.graphId
    if (graphId != null) {
      if (graphId !in context.graphIds) return false
      if (consumer.graphRequestKind == null || consumer.isOptional) return true
      val selected = selectedGraphComposition(structure, graphId) ?: return false
      return !isSupersededGraphRequest(consumer, selected.supersededRequests)
    }

    val memberOwnerClassId = consumer.memberOwnerClassId
    if (memberOwnerClassId != null) {
      return memberOwnerClassId in context.injectedMemberOwnerIds ||
        context.chain.any { graph ->
          memberOwnerClassId in graphComposition(plan, graph).injectedMemberOwnerIds
        } ||
        lookups.bindingsByMemberOwner[memberOwnerClassId].orEmpty().any { binding ->
          isBindingInContext(binding, plan)
        }
    }

    val includedContainerKey = consumer.includedContainerKey
    if (includedContainerKey != null) {
      return includedContainerKey in context.includedBindingContainers
    }

    val containerId = consumer.containerId
    if (containerId != null) {
      return isGraphMemberContainer(containerId, consumer.pointer.virtualFile, structure) ||
        containerId in queryContext.containers
    }

    if (originClassId != null) {
      return hasOriginBindingInContext(originClassId, plan)
    }

    if (consumer.contributionScopes.isNotEmpty()) {
      return consumer.contributionScopes.any { it in context.scopes }
    }

    return true
  }

  private fun hasOriginBindingInContext(
    originClassId: ClassId,
    plan: GraphQueryPlan,
  ): Boolean {
    return lookups.bindingsByOrigin[originClassId].orEmpty().any { binding ->
      isBindingInContext(binding, plan)
    }
  }

  private fun isBindingInContext(
    entry: KaBinding,
    plan: GraphQueryPlan,
  ): Boolean = bindingRejection(entry, plan) == null

  private fun bindingRejection(entry: KaBinding, plan: GraphQueryPlan): BindingRejection? {
    val contextRejection =
      bindingCandidateRejection(entry, plan.structure, plan.includeIncompatibleScopes)
    if (contextRejection != null) return contextRejection
    // Replaces removes the origin's contributions only; its own injectable type stays available
    // (a replacing stub can inject the replaced implementation directly).
    if (entry.contributionScopes.isEmpty()) return null
    val originClassId = entry.originClassId ?: return null
    if (originClassId in plan.pruning.replacedOrigins) return BindingRejection.REPLACED
    return BindingRejection.LOWER_PRIORITY.takeIf { entry in plan.pruning.lowerPriorityBindings }
  }

  private fun isBindingCandidateInContext(
    entry: KaBinding,
    structure: GraphQueryStructure,
    includeIncompatibleScopes: Boolean,
  ): Boolean = bindingCandidateRejection(entry, structure, includeIncompatibleScopes) == null

  /** A no-arg member either requests a supplied instance or the dependencies to create one. */
  private fun isSelectedAssistedRequest(
    consumer: ConsumerEntry,
    structure: GraphQueryStructure,
  ): Boolean {
    val key = consumer.assistedAccessorKey ?: return true
    val isAccessor = consumer.graphRequestKind == ConsumerEntry.GraphRequestKind.ACCESSOR
    return isAccessor == suppliesAssistedKey(key, structure, emptySet())
  }

  private fun suppliesAssistedKey(
    key: KaTypeKey,
    structure: GraphQueryStructure,
    visited: Set<GraphDeclarationId>,
  ): Boolean {
    return lookups.bindingsByKey[key].orEmpty().any { binding ->
      binding.isExplicitBinding() &&
        bindingCandidateRejection(binding, structure, true, visited) == null
    }
  }

  /** An included graph exports an assisted accessor only when it uses an explicit binding. */
  private fun isExportedAccessor(
    binding: KaBinding.GraphDependency,
    session: BindingResolutionSession,
    visited: Set<GraphDeclarationId>,
  ): Boolean {
    val owner = binding.assistedAccessorOwner ?: return true
    if (owner in visited) {
      return false
    }

    val file = owner.file ?: return false
    val graph =
      lookups.graphsByFile[file].orEmpty().find { it.declarationId == owner } ?: return false
    // An included dependency graph has one static context.
    val context =
      session.contextsFor(graph).singleOrNull { it.dynamicGraph == null } ?: return false
    val query = session.queryContext(context) ?: return false
    return suppliesAssistedKey(binding.typeKey, structureFor(session, query), visited + owner)
  }

  /** Supplies both membership filtering and the reason displayed for an unavailable binding. */
  private fun bindingCandidateRejection(
    entry: KaBinding,
    structure: GraphQueryStructure,
    includeIncompatibleScopes: Boolean,
    visited: Set<GraphDeclarationId> = emptySet(),
  ): BindingRejection? {
    val queryContext = structure.queryContext
    if (!isVisibleFrom(entry, queryContext)) return BindingRejection.NOT_VISIBLE
    if (!isContributedBindingActive(entry, structure))
      return BindingRejection.CONTRIBUTION_UNAVAILABLE
    val isUnspecializedContainerCallable =
      entry.ownerGraphId == null &&
        entry.containerId != null &&
        when (entry) {
          is KaBinding.Provided,
          is KaBinding.Alias,
          is KaBinding.Multibinding,
          is KaBinding.CustomWrapper -> true
          else -> false
        }
    if (isUnspecializedContainerCallable) {
      if (isSupersededInheritedBinding(entry, structure)) return BindingRejection.OVERRIDDEN
    }
    if (entry.isGraphPrivate && !isBindingOwnedByCurrentGraph(entry, structure))
      return BindingRejection.PRIVATE_TO_GRAPH
    val context = queryContext.graphContext
    if (isSupersededByDynamicBinding(entry, context)) return BindingRejection.DYNAMIC_REPLACEMENT
    // An implicit creator's inputs only belong to contexts created through that creator.
    if (entry is KaBinding.BoundInstance && entry.isImplicitExtensionInput) {
      val source = bindingSourceIdentity(entry) ?: return BindingRejection.OTHER_GRAPH
      val input = ImplicitCreatorInput(source, entry.typeKey)
      if (input !in context.implicitExtensionInputs) {
        return BindingRejection.OTHER_GRAPH
      }
    }
    val ownerGraphId = entry.ownerGraphId
    if (ownerGraphId != null) {
      if (entry is KaBinding.BoundInstance) {
        val ownedByContext =
          ownerGraphId in context.graphIds ||
            context.graphIds.any { it in entry.additionalOwnerGraphIds }
        if (!ownedByContext) return BindingRejection.OTHER_GRAPH
        if (isSupersededByNearerFactoryInput(entry, structure)) return BindingRejection.NEARER_INPUT
      } else {
        if (ownerGraphId !in context.graphIds) return BindingRejection.OTHER_GRAPH
        if (isSupersededByNearerInheritedBinding(entry, structure))
          return BindingRejection.OVERRIDDEN
      }
    }
    if (isContributionExcluded(entry, queryContext)) {
      return BindingRejection.EXCLUDED
    }
    // Scoped bindings only live in graphs declaring a matching scope (explicitly or implicitly
    // via the aggregation scope's conveyed @SingleIn)
    if (
      !includeIncompatibleScopes &&
        entry.scope != null &&
        entry.scope !in context.scopingAnnotations
    ) {
      return BindingRejection.INCOMPATIBLE_SCOPE
    }
    if (
      entry.contributionScopes.isNotEmpty() &&
        entry.contributionScopes.none { it in context.scopes }
    ) {
      return BindingRejection.CONTRIBUTION_SCOPE
    }
    val included =
      when (entry) {
        // Container callables are only live in graphs that wire their container in (or that
        // declare them directly on the graph). Contributed bindings pass via their scopes.
        is KaBinding.Provided,
        is KaBinding.Alias,
        is KaBinding.Multibinding,
        is KaBinding.CustomWrapper -> {
          val includedContainerKey = entry.includedContainerKey
          val containerId = entry.containerId
          if (includedContainerKey != null) {
            includedContainerKey in context.includedBindingContainers
          } else {
            entry.contributionScopes.isNotEmpty() ||
              containerId == null ||
              isGraphMemberContainer(containerId, entry.pointer.virtualFile, structure) ||
              containerId in queryContext.containers
          }
        }
        is KaBinding.BoundInstance -> {
          when {
            entry.isGraphInput -> entry.typeKey in context.includedDependencies
            entry.isBindingContainerInput -> entry.typeKey in context.includedBindingContainers
            else -> entry.containerId in context.graphClassIds
          }
        }
        is KaBinding.GraphDependency ->
          entry.ownerKey in context.includedDependencies &&
            isExportedAccessor(entry, structure.session, visited)
        // Injected classes and assisted factories are implicit bindings. Graph instances are
        // seal-time nodes that never appear in the index.
        is KaBinding.ConstructorInjected,
        is KaBinding.AssistedFactory,
        is KaBinding.GraphInstance,
        is KaBinding.GraphExtension -> true
      }
    return BindingRejection.CONTAINER_UNAVAILABLE.takeUnless { included }
  }

  private fun isSupersededByDynamicBinding(
    binding: KaBinding,
    context: GraphContext,
  ): Boolean {
    val dynamicGraph = context.dynamicGraph ?: return false
    if (binding.multibindingId != null) return false
    val hasDynamicReplacement =
      binding.typeKey in dynamicGraph.bindingKeys || binding.typeKey in dynamicGraph.containerKeys
    if (!hasDynamicReplacement) return false

    val includedContainerKey = binding.includedContainerKey
    if (includedContainerKey != null && includedContainerKey in dynamicGraph.containerKeys) {
      return false
    }
    if (binding is KaBinding.BoundInstance && binding.isBindingContainerInput) {
      val source = bindingSourceIdentity(binding)
      val isDynamicInput =
        dynamicGraph.containerInputs.any { input ->
          input.typeKey == binding.typeKey && bindingSourceIdentity(input) == source
        }
      if (isDynamicInput) return false
    }
    return true
  }

  /** Keeps excluded bindings from supplying replacements while preserving replacement chains. */
  private fun isContributionExcluded(binding: KaBinding, queryContext: GraphQueryContext): Boolean {
    val excludes = queryContext.graphContext.excludes
    if (binding.contributionScopes.isEmpty() || excludes.isEmpty()) {
      return false
    }
    val originClassId = binding.originClassId ?: return false
    if (originClassId in excludes) {
      return true
    }
    return lookups.contributionsByOrigin[originClassId].orEmpty().any { contribution ->
      contribution.scopeKeys.any(queryContext.graphContext.scopes::contains) &&
        contribution.isExcludedFrom(excludes) &&
        isVisibleFrom(contribution, queryContext)
    }
  }

  private fun isContributedBindingActive(
    binding: KaBinding,
    structure: GraphQueryStructure,
  ): Boolean {
    if (binding !in lookups.contributedBindingOwners) return true
    val ownerId = binding.ownerGraphId ?: return false
    val selected = selectedGraphComposition(structure, ownerId) ?: return false
    return binding in selected.bindings
  }

  private fun isContributedConsumerActive(
    consumer: ConsumerEntry,
    structure: GraphQueryStructure,
  ): Boolean {
    val contribution = consumer.graphContribution ?: return true
    val ownerId = consumer.graphId ?: return false
    val selected = selectedGraphComposition(structure, ownerId) ?: return false
    return contribution in selected.contributionIds
  }

  /** Uses the same precomputed selection for graph roots and source/library dependency seeding. */
  private fun isSupersededGraphRequest(
    consumer: ConsumerEntry,
    supersededRequests: Set<SourcePointerIdentity>,
  ): Boolean {
    // Optional concrete accessors remain eligible for a binding that replaces their default.
    if (consumer.graphRequestKind == null || consumer.isOptional) {
      return false
    }
    if (supersededRequests.isEmpty()) {
      return false
    }
    val source =
      consumer.lifecycleRequest?.declaration?.sourceIdentity
        ?: consumer.sourceIdentity
        ?: return false
    return source in supersededRequests
  }

  private fun isGraphMemberContainer(
    containerId: ClassId,
    file: VirtualFile?,
    structure: GraphQueryStructure,
  ): Boolean {
    val queryContext = structure.queryContext
    val context = queryContext.graphContext
    if (containerId in context.graphClassIds) return true
    val reference = GraphReference(containerId, file)
    for ((index, graph = value) in context.chain.withIndex()) {
      checkCanceledEvery(index)
      val composition = selectedGraphComposition(structure, graph.declarationId)?.composition
      if (composition != null && reference in composition.supertypeDeclarations) return true
    }
    return false
  }

  private fun isSupersededInheritedBinding(
    binding: KaBinding,
    structure: GraphQueryStructure,
  ): Boolean {
    val pointerIdentity = bindingSourceIdentity(binding) ?: return false
    for ((graphIndex = index, graphId = value) in
      structure.queryContext.graphContext.graphIds.withIndex()) {
      checkCanceledEvery(graphIndex)
      val identity = SpecializedDeclarationIdentity(graphId, pointerIdentity, binding.javaClass)
      if (identity in lookups.specializedDeclarationIdentities) return true
      for ((candidateIndex = index, candidate = value) in
        lookups.contributedSpecializedDeclarations[identity].orEmpty().withIndex()) {
        checkCanceledEvery(candidateIndex)
        if (isContributedBindingActive(candidate, structure)) return true
      }
    }
    return false
  }

  private fun isFactoryInputOwnedBy(
    binding: KaBinding.BoundInstance,
    graphId: GraphDeclarationId,
  ): Boolean {
    return binding.ownerGraphId == graphId || graphId in binding.additionalOwnerGraphIds
  }

  /** A child factory input replaces an ancestor's separate parameter of the same type. */
  private fun isSupersededByNearerFactoryInput(
    binding: KaBinding.BoundInstance,
    structure: GraphQueryStructure,
  ): Boolean {
    val context = structure.queryContext.graphContext
    if (context.chain.size < 2) return false
    if (!binding.isGraphInput && !binding.isBindingContainerInput) return false

    val inputOwners = structure.nearestFactoryInputOwners
    val nearestOwner =
      if (binding.isGraphInput) {
        inputOwners.dependencies[binding.typeKey]
      } else {
        inputOwners.containers[binding.typeKey]
      }
    return nearestOwner != null && !isFactoryInputOwnedBy(binding, nearestOwner)
  }

  /** The same inherited declaration belongs to the nearest graph that can expose it. */
  private fun isSupersededByNearerInheritedBinding(
    binding: KaBinding,
    structure: GraphQueryStructure,
  ): Boolean {
    val queryContext = structure.queryContext
    val context = queryContext.graphContext
    if (context.chain.size < 2) return false
    val ownerGraphId = binding.ownerGraphId ?: return false
    val sourceIdentity = bindingSourceIdentity(binding) ?: return false
    for ((graphIndex = index, graph = value) in context.chain.withIndex()) {
      checkCanceledEvery(graphIndex)
      val graphId = graph.declarationId
      if (graphId == ownerGraphId) return false
      val identity =
        SpecializedBindingIdentity(graphId, sourceIdentity, binding.javaClass, binding.typeKey)
      // An intermediate graph's private declaration cannot hide a public farther ancestor from a
      // grandchild. A private declaration is only available to the graph that owns it.
      if (identity in lookups.specializedBindingIdentities) {
        if (graphId == context.graph.declarationId) return true
        if (lookups.specializedBindingIdentities[identity] == true) return true
      }
      for ((candidateIndex = index, candidate = value) in
        lookups.contributedSpecializedBindings[identity].orEmpty().withIndex()) {
        checkCanceledEvery(candidateIndex)
        if (!isContributedBindingActive(candidate, structure)) continue
        if (graphId == context.graph.declarationId || !candidate.isGraphPrivate) return true
      }
    }
    return false
  }

  private fun isSupersededInheritedConsumer(
    consumer: ConsumerEntry,
    structure: GraphQueryStructure,
  ): Boolean {
    val pointerIdentity = consumer.sourceIdentity ?: return false
    for ((graphIndex = index, graphId = value) in
      structure.queryContext.graphContext.graphIds.withIndex()) {
      checkCanceledEvery(graphIndex)
      val identity = SpecializedConsumerIdentity(graphId, pointerIdentity)
      if (identity in lookups.specializedConsumerIdentities) return true
      for ((candidateIndex = index, candidate = value) in
        lookups.contributedSpecializedConsumers[identity].orEmpty().withIndex()) {
        checkCanceledEvery(candidateIndex)
        if (isContributedConsumerActive(candidate, structure)) return true
      }
    }
    return false
  }

  private fun <T : KaBinding> List<T>.withoutDuplicateAssistedFactories(
    requestedKey: KaTypeKey? = null,
  ): List<T> {
    if (size < 2) return this
    if (requestedKey != null && requestedKey !in lookups.duplicatedAssistedFactoryKeys) return this
    if (requestedKey == null && none { it is KaBinding.AssistedFactory }) return this
    if (requestedKey == null && lookups.duplicatedAssistedFactoryKeys.isEmpty()) return this
    val seen = HashSet<Triple<ClassId?, VirtualFile?, KaTypeKey>>()
    return filter { binding ->
      binding !is KaBinding.AssistedFactory ||
        seen.add(Triple(binding.originClassId, binding.pointer.virtualFile, binding.typeKey))
    }
  }

  internal fun pointerIdentity(pointer: SmartPsiElementPointer<*>): SourcePointerIdentity? {
    return resolutionInputs.sourceIdentity(pointer)
  }

  private fun bindingSourceIdentity(binding: KaBinding): SourcePointerIdentity? {
    lookups.bindingSourceIdentities[binding]?.let {
      return it
    }
    return null
  }

  internal fun sourceIdentityFor(binding: KaBinding): SourcePointerIdentity? {
    return bindingSourceIdentity(binding)
  }

  private fun isVisibleFrom(entry: KaBinding, queryContext: GraphQueryContext): Boolean {
    return isVisibleFrom(
      entry.pointer,
      bindingSourceIdentity(entry),
      entry.hintAvailability,
      queryContext.graphModule,
      queryContext.resolutionScope,
    )
  }

  private fun isVisibleFrom(
    entry: ContributionEntry,
    queryContext: GraphQueryContext,
  ): Boolean {
    return isVisibleFrom(
      entry.pointer,
      entry.sourceIdentity,
      entry.hintAvailability,
      queryContext.graphModule,
      queryContext.resolutionScope,
    )
  }

  /** The same session-free identity for an enclosing source declaration already under a read. */
  internal fun sourceIdentity(element: PsiElement): SourcePointerIdentity? {
    val file = element.containingFile?.virtualFile ?: return null
    val range = element.textRange ?: return null
    return SourcePointerIdentity(file, range.startOffset, range.endOffset)
  }

  /** Separate graph specializations can share a navigation target without resolving identically. */
  fun distinctBindingDeclarations(entries: Collection<KaBinding>): List<KaBinding> {
    if (entries.size < 2) return entries.toList()
    val seen = HashSet<BindingDeclarationIdentity>()
    val result = ArrayList<KaBinding>(entries.size)
    for (binding in entries) {
      val sourceIdentity = bindingSourceIdentity(binding)
      if (sourceIdentity == null) {
        result += binding
        continue
      }
      val identity = BindingDeclarationIdentity(sourceIdentity, binding.javaClass, binding.typeKey)
      if (seen.add(identity)) result += binding
    }
    return result
  }

  /** The same source declaration can consume different concrete dependencies in each graph. */
  internal fun bindingResolutionIdentities(entries: Collection<KaBinding>): Set<Any> {
    if (entries.isEmpty()) return emptySet()
    val result = HashSet<Any>(entries.size)
    for (binding in entries) {
      val sourceIdentity = bindingSourceIdentity(binding)
      val identity =
        if (sourceIdentity == null) {
          binding
        } else {
          BindingResolutionIdentity(
            sourceIdentity,
            binding.javaClass,
            binding.contextualTypeKey,
            binding.dependencies,
          )
        }
      result += identity
    }
    return result
  }

  internal data class SourcePointerIdentity(
    val file: VirtualFile,
    val startOffset: Int,
    val endOffset: Int,
  )

  private data class BindingResolutionIdentity(
    val pointer: SourcePointerIdentity,
    val bindingClass: Class<*>,
    val contextKey: KaContextualTypeKey,
    val dependencies: List<KaContextualTypeKey>,
  )

  internal class ContributionSelection(
    val entries: List<ContributionEntry>,
    val declarationIds: Set<GraphReference>,
    val removed: Set<ClassId>,
  )

  internal class SelectedGraphComposition(
    val composition: GraphComposition,
    val selection: ContributionSelection,
    val contributionIds: Set<GraphReference>,
    val bindings: Set<KaBinding>,
    val supersededRequests: Set<SourcePointerIdentity>,
  )

  internal class GraphQueryStructure(
    val session: BindingResolutionSession,
    val queryContext: GraphQueryContext,
    val aggregateSelection: ContributionSelection,
    val compositionsByOwner: Map<GraphDeclarationId, SelectedGraphComposition>,
    val currentOwnerOwnContainers: Set<ClassId>,
    val nearestFactoryInputOwners: NearestFactoryInputOwners,
  )

  internal class ContributionPruning(
    val replacedOrigins: Set<ClassId>,
    val lowerPriorityBindings: Set<KaBinding>,
    val removedOrigins: Set<ClassId>,
  )

  internal class GraphQueryPlan(
    index: BindingIndex,
    val structure: GraphQueryStructure,
    val pruning: ContributionPruning,
    val includeIncompatibleScopes: Boolean,
  ) {
    val generatedBindings = GeneratedGraphBindings(index, this)
  }

  private data class GraphAccessorIdentity(
    val pointer: SourcePointerIdentity,
    val contextKey: KaContextualTypeKey,
    val kind: ConsumerEntry.GraphRequestKind,
    val injectedMemberPointer: SourcePointerIdentity?,
    val optional: Boolean,
    val isSuspend: Boolean,
  )

  internal data class NearestFactoryInputOwners(
    val dependencies: Map<KaTypeKey, GraphDeclarationId>,
    val containers: Map<KaTypeKey, GraphDeclarationId>,
  )

  /** Renamed type parameters compete only when the pattern, qualifier and bounds agree. */
  private class GenericPriorityKey(private val template: KaBinding) {
    override fun equals(other: Any?): Boolean {
      if (other !is GenericPriorityKey) {
        return false
      }

      // Repeated lookups must find the same declaration even while its pattern is incomplete.
      return template === other.template || template.isAlphaEquivalentTo(other.template)
    }

    override fun hashCode(): Int = template.typeKey.genericLookupKey().hashCode()
  }

  private data class MapPriorityKey(
    val multibindingId: String,
    val mapKeyValue: String,
  )

  private fun contributionPruning(
    structure: GraphQueryStructure,
    includeIncompatibleScopes: Boolean,
  ): ContributionPruning {
    val replaced = replacedOrigins(structure, includeIncompatibleScopes)
    val lowerPriority = lowerPriorityBindings(structure, includeIncompatibleScopes, replaced)
    val removed =
      removedContributionOrigins(
        structure,
        includeIncompatibleScopes,
        replaced,
        lowerPriority,
      )
    return ContributionPruning(replaced, lowerPriority, removed)
  }

  private fun replacedOrigins(
    structure: GraphQueryStructure,
    includeIncompatibleScopes: Boolean,
  ): Set<ClassId> {
    // Replacements may come from interface contributions with no binding. Start with the shared
    // merge plan, then add replacements from active bindings.
    return buildSet {
      addAll(structure.aggregateSelection.removed)
      for ((index, binding = value) in lookups.bindingsWithReplacements.withIndex()) {
        checkCanceledEvery(index)
        if (!isBindingCandidateInContext(binding, structure, includeIncompatibleScopes)) continue
        addAll(binding.replaces)
      }
    }
  }

  /** Priority applies to individual surviving contributed bindings after explicit replacements. */
  private fun lowerPriorityBindings(
    structure: GraphQueryStructure,
    includeIncompatibleScopes: Boolean,
    replaced: Set<ClassId>,
  ): Set<KaBinding> {
    val prioritized = buildList {
      for ((index, binding = value) in lookups.priorityEligibleBindings.withIndex()) {
        checkCanceledEvery(index)
        val originClassId = binding.originClassId ?: continue
        if (
          originClassId !in replaced &&
            isBindingCandidateInContext(binding, structure, includeIncompatibleScopes)
        ) {
          add(binding)
        }
      }
    }
    if (prioritized.size < 2) return emptySet()

    val lowerPriority = mutableSetOf<KaBinding>()
    for ((graphIndex = index, graph = value) in
      structure.queryContext.graphContext.chain.withIndex()) {
      checkCanceledEvery(graphIndex)
      val levelBindings = prioritized.filterIndexed { index, binding ->
        checkCanceledEvery(index)
        binding.contributionScopes.any(graph.scopeKeys::contains)
      }
      lowerPriority += selectLowerPriorityBindings(levelBindings)
    }
    return lowerPriority.toSet()
  }

  private fun removedContributionOrigins(
    structure: GraphQueryStructure,
    includeIncompatibleScopes: Boolean,
    replaced: Set<ClassId>,
    lowerPriority: Set<KaBinding>,
  ): Set<ClassId> {
    if (lowerPriority.isEmpty()) return replaced

    val queryContext = structure.queryContext
    return buildSet {
      addAll(replaced)
      for ((index, binding = value) in lowerPriority.withIndex()) {
        checkCanceledEvery(index)
        val originClassId = binding.originClassId ?: continue
        if (originClassId in this) continue

        val hasSurvivingBinding =
          lookups.bindingsByOrigin[originClassId].orEmpty().any { candidate ->
            candidate.contributionScopes.isNotEmpty() &&
              candidate !in lowerPriority &&
              isBindingCandidateInContext(candidate, structure, includeIncompatibleScopes)
          }
        if (hasSurvivingBinding) continue

        val hasNonBindingContribution =
          lookups.contributionsByOrigin[originClassId].orEmpty().withIndex().any {
            (contributionIndex = index, contribution = value) ->
            checkCanceledEvery(contributionIndex)
            contribution.kind != ContributionEntry.Kind.OTHER &&
              contribution.scopeKeys.any(queryContext.graphContext.scopes::contains) &&
              isVisibleFrom(contribution, queryContext)
          }
        if (!hasNonBindingContribution) add(originClassId)
      }
    }
  }

  private fun selectLowerPriorityBindings(candidates: List<KaBinding>): Set<KaBinding> {
    return computeLowerPriorityContributions(
      candidates,
      ensureActive = ProgressManager::checkCanceled,
      conflictKeySelector = { binding ->
        val multibindingId = binding.multibindingId
        when {
          multibindingId != null ->
            MapPriorityKey(multibindingId, checkNotNull(binding.mapKeyValue))
          binding.genericSignature != null -> GenericPriorityKey(binding)
          else -> binding.typeKey
        }
      },
      prioritySelector = KaBinding::priority,
    )
  }

  /** Drops bindings replaced by other surviving contributions, via the shared merge engine. */
  private fun applyReplaces(entries: List<KaBinding>): List<KaBinding> {
    return applyExcludesAndReplaces(entries, ensureActive = ProgressManager::checkCanceled)
  }

  internal fun consumersFor(
    session: BindingResolutionSession,
    bindingEntries: Collection<KaBinding>,
    graphPath: GraphPath? = null,
  ): List<ConsumerEntry> {
    val bindingSet = bindingEntries.toSet()
    val result = LinkedHashSet<ConsumerEntry>()
    val candidates = LinkedHashSet<ConsumerEntry>()
    for (entry in bindingSet) {
      val multibindingId = entry.multibindingId
      if (entry.genericSignature != null) {
        // A generic declaration serves every consumer whose key its pattern matches.
        for (consumer in consumersForGenericBinding(entry)) {
          ProgressManager.checkCanceled()
          if (derivedBindingFor(entry, consumer.key) != null) {
            candidates += consumer
          }
        }
      } else if (multibindingId != null) {
        candidates += lookups.consumersByMultibindingId[multibindingId].orEmpty()
      } else {
        candidates += lookups.consumersByKey[entry.typeKey].orEmpty()
      }
    }

    for (consumer in candidates) {
      ProgressManager.checkCanceled()
      val resolution = resolveConsumer(session, consumer)
      val pinnedBindings = graphPath?.let { resolution.perContext.matchingContextEntry(it)?.value }
      val resolvesToEntry =
        if (graphs.isEmpty()) {
          // Without graphs the consumer's module determines which declarations it can see.
          resolution.global.any { it in bindingSet }
        } else if (pinnedBindings != null) {
          pinnedBindings.any { it.declarationBinding() in bindingSet }
        } else {
          resolution.perContext.values.any { contextBindings ->
            contextBindings.any { it.declarationBinding() in bindingSet }
          }
        }
      if (resolvesToEntry) {
        result += consumer
      }
    }
    return result.toList()
  }

  fun bindingEntriesAt(element: KtElement): List<KaBinding> {
    val file = element.containingFile?.virtualFile ?: return emptyList()
    return lookups.bindingsByFile[file].orEmpty().withoutDuplicateAssistedFactories().filter {
      !it.isValidationOnlyAssistedTarget() && it.pointer.element === element
    }
  }

  internal fun bindingEntriesInFile(file: VirtualFile): List<KaBinding> {
    return lookups.bindingsByFile[file].orEmpty().withoutDuplicateAssistedFactories().filterNot {
      it.isValidationOnlyAssistedTarget()
    }
  }

  internal fun consumerEntriesInFile(file: VirtualFile): List<ConsumerEntry> {
    val entries = lookups.consumersByFile[file].orEmpty()
    val specializedIdentities =
      entries
        .asSequence()
        .filter { it.graphId != null && it.graphRequestKind == null }
        .mapNotNull { it.sourceIdentity }
        .toSet()
    if (specializedIdentities.isEmpty()) return entries
    return entries.filter { entry ->
      val identity = entry.sourceIdentity
      identity == null || identity !in specializedIdentities || entry.graphId != null
    }
  }

  /** All consumer entries anchored at [element]. Injector members anchor one per injected key. */
  fun consumerEntriesAt(element: KtElement): List<ConsumerEntry> {
    val file = element.containingFile?.virtualFile ?: return emptyList()
    val entries = lookups.consumersByFile[file].orEmpty().filter { it.pointer.element === element }
    val hasSpecializedEntries = entries.any { it.graphId != null && it.graphRequestKind == null }
    if (!hasSpecializedEntries) return entries
    return entries.filter { it.graphId != null }
  }

  fun graphEntryAt(element: KtElement): KaGraphDeclaration? {
    val file = element.containingFile?.virtualFile ?: return null
    return lookups.graphsByFile[file].orEmpty().firstOrNull { it.pointer.element === element }
  }

  internal fun graphEntriesInFile(file: VirtualFile): List<KaGraphDeclaration> {
    return lookups.graphsByFile[file].orEmpty()
  }

  /** Refreshes a retained graph declaration against this index. */
  fun graphFor(graph: KaGraphDeclaration): KaGraphDeclaration? {
    return graphs.firstOrNull { it.declarationId == graph.declarationId }
  }

  fun assistedSiteAt(element: KtElement): AssistedSite? {
    val file = element.containingFile?.virtualFile ?: return null
    return lookups.assistedSitesByFile[file].orEmpty().firstOrNull {
      it.pointer.element === element
    }
  }

  internal fun assistedSitesInFile(file: VirtualFile): List<AssistedSite> {
    return lookups.assistedSitesByFile[file].orEmpty()
  }

  fun contributionsForScopes(scopeKeys: Set<ClassId>): List<ContributionEntry> {
    if (scopeKeys.isEmpty()) return emptyList()
    if (scopeKeys.size == 1) return lookups.contributionsByScope[scopeKeys.first()].orEmpty()
    val result = linkedSetOf<ContributionEntry>()
    for ((index, scope = value) in scopeKeys.withIndex()) {
      checkCanceledEvery(index)
      result += lookups.contributionsByScope[scope].orEmpty()
    }
    return result.toList()
  }

  fun graphsForScopes(scopeKeys: Set<ClassId>): List<KaGraphDeclaration> {
    if (scopeKeys.isEmpty()) return emptyList()
    return graphs.filterIndexed { index, graph ->
      checkCanceledEvery(index)
      graph.scopeKeys.any(scopeKeys::contains)
    }
  }

  companion object {
    internal fun fromBuilder(data: FrozenBindingIndexData): BindingIndex = BindingIndex(data)

    val EMPTY =
      BindingIndexBuilder(IndexGenerationToken.EMPTY)
        .apply {
          resolutionInputs =
            BindingIndexResolutionInputs(FileOrdinalTable.EMPTY, emptyMap(), emptyMap())
          capturedBindingSourceIdentities = emptyMap()
        }
        .build()
  }
}

private fun KaBinding.isValidationOnlyAssistedTarget(): Boolean {
  return this is KaBinding.ConstructorInjected && isAssisted
}

/** The result of resolving a consumer against every concrete graph context in the project. */
internal class ConsumerResolution(
  /** Candidates visible from the consumer's module. */
  val global: List<KaBinding>,
  /** Graph-filtered candidates for every concrete parent path containing the consumer. */
  val perContext: Map<GraphContext, List<KaBinding>>,
  hasGraphs: Boolean,
  index: BindingIndex,
) {
  /** Bindings available in at least one applicable context, retained for navigation. */
  val candidateBindings: List<KaBinding>

  /**
   * Bindings shared by every applicable graph context, or [global] when the index has no graphs.
   * `null` means the contexts produce different binding sets; an empty list means no binding was
   * found in any applicable context.
   */
  val uniformBindings: List<KaBinding>?

  /** Applicable graph contexts where no binding was found. */
  val emptyContexts: Set<GraphContext>

  init {
    if (!hasGraphs) {
      candidateBindings = global
      uniformBindings = global
      emptyContexts = emptySet()
    } else if (perContext.isEmpty()) {
      candidateBindings = emptyList()
      uniformBindings = emptyList()
      emptyContexts = emptySet()
    } else if (perContext.size == 1) {
      val [context, bindings] = perContext.entries.single()
      val distinctBindings = bindings.distinct()
      candidateBindings = index.distinctBindingDeclarations(distinctBindings)
      uniformBindings = distinctBindings
      emptyContexts = if (distinctBindings.isEmpty()) setOf(context) else emptySet()
    } else {
      candidateBindings = index.distinctBindingDeclarations(perContext.values.flatten())
      emptyContexts = perContext.filterValues { it.isEmpty() }.keys
      val firstBindings = perContext.values.first().distinct()
      val firstBindingSet = index.bindingResolutionIdentities(firstBindings)
      val contextsAgree =
        perContext.values.all { index.bindingResolutionIdentities(it) == firstBindingSet }
      uniformBindings = if (contextsAgree) firstBindings else null
    }
  }
}

private fun isVisibleFrom(
  pointer: SmartPsiElementPointer<*>,
  sourceIdentity: BindingIndex.SourcePointerIdentity?,
  hintAvailability: HintAvailability?,
  useSiteModule: KaModule?,
  resolutionScope: DeclarationResolutionScope?,
): Boolean {
  if (hintAvailability != null) {
    if (useSiteModule == null || !hintAvailability.isVisibleFrom(useSiteModule)) return false
  }
  if (resolutionScope is FrozenDeclarationResolutionScope) {
    val file = sourceIdentity?.file ?: pointer.virtualFile
    return resolutionScope.contains(file)
  }
  val element = pointer.element ?: return false
  return resolutionScope?.contains(element) ?: true
}
