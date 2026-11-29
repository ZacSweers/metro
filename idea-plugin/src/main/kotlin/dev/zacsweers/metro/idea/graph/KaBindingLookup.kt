// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.idea.graph

import com.intellij.openapi.progress.ProgressManager
import dev.zacsweers.metro.compiler.MetroClassIds
import dev.zacsweers.metro.compiler.MetroOptions
import dev.zacsweers.metro.compiler.graph.MAX_DERIVED_BINDING_DEPTH
import dev.zacsweers.metro.compiler.graph.isDivergentDerivation
import dev.zacsweers.metro.compiler.graph.isMultibindingReplacedByDirectBinding
import dev.zacsweers.metro.idea.model.BindingIndex
import dev.zacsweers.metro.idea.model.BindingResolutionSession
import dev.zacsweers.metro.idea.model.BindingTier
import dev.zacsweers.metro.idea.model.DerivedBindingVerifier
import dev.zacsweers.metro.idea.model.GraphContext
import dev.zacsweers.metro.idea.model.GraphPath
import dev.zacsweers.metro.idea.model.GraphQueryContext
import dev.zacsweers.metro.idea.model.KaAnnotationSnapshot
import dev.zacsweers.metro.idea.model.KaAnnotationValueSnapshot
import dev.zacsweers.metro.idea.model.KaBinding
import dev.zacsweers.metro.idea.model.KaBindingSelection
import dev.zacsweers.metro.idea.model.KaContextualTypeKey
import dev.zacsweers.metro.idea.model.KaGraphDeclaration
import dev.zacsweers.metro.idea.model.KaTypeKey
import dev.zacsweers.metro.idea.model.canonicalContextKey
import dev.zacsweers.metro.idea.model.graphDepthOf
import dev.zacsweers.metro.idea.model.graphTypeKey
import dev.zacsweers.metro.idea.model.isDirectGraphDeclaration
import dev.zacsweers.metro.idea.model.multibindingId
import dev.zacsweers.metro.idea.model.selectBindingsForKey
import org.jetbrains.kotlin.name.ClassId
import org.jetbrains.kotlin.name.Name
import org.jetbrains.kotlin.name.StandardClassIds

/**
 * A whole `Set` or `Map` binding for [key] that hides multibinding [contributions] for the same
 * key. [contributions] also holds any `@Multibinds` declarations. Lookup uses the whole binding.
 */
internal class KaMultibindingConflict(
  val key: KaTypeKey,
  val isMap: Boolean,
  val directBindings: List<KaBinding>,
  val contributions: List<KaBinding>,
)

/** The session and compiler options belonging to a parent graph's own declaration module. */
internal class ParentGraphLookup(
  val session: BindingResolutionSession,
  val queryContext: GraphQueryContext,
  val options: MetroOptions,
) {
  val index: BindingIndex
    get() = session.index
}

/**
 * The Analysis API analog of the compiler's `BindingLookup`. Resolves bindings for requested keys
 * on demand, so only keys reachable from the seal roots are ever looked up.
 *
 * Direct keys pull from the session's index through [queryContext]'s membership rules. Its graph
 * context merges the extension parent chain, while its module gates declaration visibility.
 * Multibinding keys synthesize multibinding nodes.
 */
internal class KaBindingLookup(
  private val session: BindingResolutionSession,
  private val queryContext: GraphQueryContext,
  private val options: MetroOptions,
  private val resolveParentGraph: (GraphContext) -> ParentGraphLookup? = { null },
) {
  private val index = session.index
  private val graph: KaGraphDeclaration = queryContext.graphContext.graph
  internal val queryPlan = session.validationPlan(queryContext)

  /**
   * Element bindings by their synthetic qualifier-swapped keys. A multibinding's dependencies use
   * these keys, so the graph core requests them right after populating the multibinding. This map
   * answers those requests.
   */
  private val syntheticElements = HashMap<KaTypeKey, KaBinding>()

  /** Parent-scoped bindings remapped to graph dependency nodes, one per key. */
  private val parentDependencies = HashMap<KaTypeKey, KaBinding>()

  /** Bindings this context delegates upward. The parent seal must validate them as its own. */
  private val reservedForParent = LinkedHashMap<KaTypeKey, KaBinding>()

  /** The key that holds each qualified scoped class's binding in this graph, by unqualified key. */
  private val scopedClassKeys = HashMap<KaTypeKey, KaTypeKey>()

  /** The alias made for a qualified scoped class's second key. Each lookup returns the same one. */
  private val scopedClassAliases = HashMap<KaTypeKey, KaBinding.Alias>()

  /** Containers and classes the child context itself wires, whose bindings never delegate. */
  private val childLocalContainerIds: Set<ClassId> by
    lazy(LazyThreadSafetyMode.NONE) {
      val child = queryContext.graphContext.chain.first()
      buildSet {
        addAll(child.selfIds)
        addAll(child.supertypeIds)
        for (supertype in index.graphComposition(queryPlan).supertypeDeclarations) {
          add(supertype.classId)
        }
        addAll(index.graphOwnContainers(child, queryPlan))
      }
    }

  /**
   * Settles generic provider bounds the snapshots can't decide, in sessions anchored at this
   * graph's declaration. It's null when the index has no generic declarations.
   */
  internal val derivedBindingVerifier: DerivedBindingVerifier? =
    if (index.hasGenericBindings) {
      DerivedBindingVerifier(AnalysisBoundSubtypeCheck(graph.pointer))
    } else {
      null
    }

  /** Each key the derived stage resolved, with its derived binding. */
  private val derivedBindings = HashMap<KaTypeKey, KaBinding>()

  /** Keys several generic declarations matched with no most specific one, with every match. */
  private val ambiguousDerived = LinkedHashMap<KaTypeKey, List<KaBinding>>()

  /**
   * Keys the derived stage rejected because their derivation kept growing or passed the depth
   * limit. The graph reports these instead of a missing binding.
   */
  private val divergentDerived = LinkedHashMap<KaTypeKey, DivergentDerivedBinding>()

  /**
   * The derived bindings whose generic declaration this graph selected for a key it requested. An
   * ambiguous key adds every match. A generic declaration the graph includes but never matched
   * isn't here.
   */
  private val usedDerived = LinkedHashSet<KaBinding>()

  val usedDerivedBindings: Set<KaBinding>
    get() = usedDerived

  val ambiguousDerivedBindings: Map<KaTypeKey, List<KaBinding>>
    get() = ambiguousDerived

  val divergentDerivedBindings: Map<KaTypeKey, DivergentDerivedBinding>
    get() = divergentDerived

  /**
   * The key of the binding that first requested each key this lookup resolved. Roots map to null.
   * The derived stage walks these links to see its whole chain. They're only recorded when the
   * index has generic declarations.
   */
  private val requesterKeys = HashMap<KaTypeKey, KaTypeKey?>()

  /** A lazily built view of the parent context for transitive suspend resolution. */
  private var parentSuspendLookup: KaBindingLookup? = null
  private var parentSuspendAnalysis: SuspendBindingAnalysis? = null
  private var parentSuspendAnalysisChecked = false

  val reservedParentBindings: Map<KaTypeKey, KaBinding>
    get() = reservedForParent

  /** Makes a child-only synthetic multibinding element available to its owning parent graph. */
  fun registerReservedBinding(binding: KaBinding) {
    syntheticElements.putIfAbsent(binding.typeKey, binding)
  }

  /** Releases lookup state once the graph is populated and validated. */
  fun clear() {
    syntheticElements.clear()
    derivedBindings.clear()
    usedDerived.clear()
    ambiguousDerived.clear()
    divergentDerived.clear()
    requesterKeys.clear()
    derivedBindingVerifier?.clear()
    parentDependencies.clear()
    reservedForParent.clear()
    scopedClassKeys.clear()
    scopedClassAliases.clear()
    parentSuspendLookup?.clear()
    parentSuspendLookup = null
    parentSuspendAnalysis = null
    parentSuspendAnalysisChecked = false
  }

  /**
   * Resolves the bindings satisfying [contextKey]. An empty result means missing. Duplicates are
   * reported through [onDuplicate] and resolution continues with the first. A whole `Set` or `Map`
   * binding that hides contributions is reported through [onMultibindingConflict] and still wins.
   * [requestingKey] is the key of the binding that requested [contextKey], or null for a root.
   */
  fun lookup(
    contextKey: KaContextualTypeKey,
    requestingKey: KaTypeKey? = null,
    onMultibindingConflict: (KaMultibindingConflict) -> Unit = {},
    onDuplicate: (KaTypeKey, List<KaBinding>) -> Unit,
  ): Set<KaBinding> {
    val resolved = resolve(contextKey, requestingKey, onMultibindingConflict, onDuplicate)
    if (index.hasGenericBindings) {
      recordRequester(contextKey.typeKey, requestingKey, resolved)
    }

    return resolved
  }

  /**
   * Records which binding first requested [key] once it resolved. Population is breadth-first, so
   * the first requester is the discovery path.
   */
  private fun recordRequester(key: KaTypeKey, requestingKey: KaTypeKey?, resolved: Set<KaBinding>) {
    if (resolved.isEmpty()) {
      return
    }

    if (key in requesterKeys) {
      return
    }

    requesterKeys[key] = requestingKey
  }

  private fun resolve(
    contextKey: KaContextualTypeKey,
    requestingKey: KaTypeKey?,
    onMultibindingConflict: (KaMultibindingConflict) -> Unit,
    onDuplicate: (KaTypeKey, List<KaBinding>) -> Unit,
  ): Set<KaBinding> {
    ProgressManager.checkCanceled()
    val typeKey = contextKey.typeKey
    syntheticElements[typeKey]?.let {
      return setOf(delegateToParentIfScoped(it))
    }

    if (typeKey in divergentDerivedBindings) {
      return emptySet()
    }

    val selection =
      index.selectBindingsForKey(
        contextKey,
        queryPlan,
        derivedBindingVerifier = derivedBindingVerifier,
      ) ?: return emptySet()

    return when (selection.tier) {
      BindingTier.MULTIBINDING ->
        synthesizeMultibinding(
          contextKey,
          checkNotNull(contextKey.multibindingId()),
          selection.multibindingContributions,
          selection.multibindingDeclarations,
        )
      BindingTier.EXPLICIT,
      BindingTier.IMPLICIT -> {
        // Only collisions within the selected tier are duplicates.
        if (selection.bindings.size > 1) onDuplicate(typeKey, selection.bindings)

        // The explicit binding still wins so the rest of the graph can be validated.
        if (selection.tier == BindingTier.EXPLICIT) {
          findMultibindingConflict(contextKey, selection.bindings)?.let(onMultibindingConflict)
        }

        val binding = selection.bindings.first()

        // A scoped class requested under a second key reads the first key's binding.
        val scopedClassAlias = aliasToScopedClassKey(binding)
        if (scopedClassAlias != null) {
          setOf(scopedClassAlias)
        } else {
          setOf(delegateToParentIfScoped(binding))
        }
      }
      BindingTier.DERIVED -> resolveDerived(typeKey, selection, requestingKey)
      BindingTier.ASSISTED_TARGET,
      BindingTier.GENERATED_GRAPH,
      BindingTier.OPTIONAL -> setOf(selection.bindings.first())
    }
  }

  /**
   * Returns an alias from [binding]'s key to the key that already holds its class in this graph.
   * Returns null when [binding] holds the class itself.
   *
   * A scoped class has one instance in a graph. A class with a qualifier resolves requests with and
   * without it, so two keys can reach the class. The first key keeps the binding. The second key
   * reads it. This mirrors the compiler's `BindingLookup.aliasToScopedClassKey`.
   */
  private fun aliasToScopedClassKey(binding: KaBinding): KaBinding.Alias? {
    if (binding !is KaBinding.ConstructorInjected) {
      return null
    }

    // A class without a qualifier resolves one key.
    val hasOneKey = binding.classQualifier == null
    if (binding.scope == null || hasOneKey) {
      return null
    }

    val key = binding.typeKey
    val unqualifiedKey = key.copy(qualifier = null)
    val firstKey = scopedClassKeys.getOrPut(unqualifiedKey) { key }
    if (firstKey == key) {
      return null
    }

    return scopedClassAliases.getOrPut(key) {
      KaBinding.Alias(
        pointer = binding.pointer,
        typeKey = key,
        consumedKey = firstKey.canonicalContextKey(),
        isSynthetic = true,
      )
    }
  }

  /**
   * Mirrors the compiler's `Metro/MultibindingConflict` check. Returns the conflict when the whole
   * `Set` or `Map` [directBindings] for [contextKey] hide multibinding contributions or
   * `@Multibinds` declarations. Returns null otherwise.
   *
   * A closer graph's whole binding replaces contributions and declarations from farther graphs, as
   * decided by [isMultibindingReplacedByDirectBinding]. A dynamic container's whole binding
   * replaces the multibinding on purpose, and contributions from dynamic containers never conflict.
   */
  private fun findMultibindingConflict(
    contextKey: KaContextualTypeKey,
    directBindings: List<KaBinding>,
  ): KaMultibindingConflict? {
    val collectionId = contextKey.multibindingId() ?: return null
    val typeKey = contextKey.typeKey
    val dynamicGraph = queryContext.graphContext.dynamicGraph
    val isDynamicReplacement = dynamicGraph != null && typeKey in dynamicGraph.bindingKeys
    if (isDynamicReplacement) {
      return null
    }

    // Keep only the contributions and declarations that the whole binding doesn't replace.
    val directDepth = directDepthOf(directBindings)
    val dynamicContainerKeys = dynamicGraph?.containerKeys.orEmpty()
    val contributions =
      index.multibindingContributions(collectionId, queryPlan).filter { contribution ->
        val isDynamic = contribution.includedContainerKey in dynamicContainerKeys
        !isDynamic && !isReplacedBy(contribution, directDepth)
      }
    val declarations =
      index.bindingsForKey(typeKey, queryPlan).filter { candidate ->
        candidate is KaBinding.Multibinding && !isReplacedBy(candidate, directDepth)
      }
    if (contributions.isEmpty() && declarations.isEmpty()) {
      return null
    }

    return KaMultibindingConflict(
      key = typeKey,
      isMap = typeKey.type.classId == StandardClassIds.Map,
      directBindings = directBindings,
      contributions = contributions + declarations,
    )
  }

  /**
   * Returns the graph level of the nearest whole binding in [directBindings]. Returns null if any
   * of them isn't a graph's own declaration or has no known level. An unknown level never replaces
   * a contribution.
   */
  private fun directDepthOf(directBindings: List<KaBinding>): Int? {
    var nearest: Int? = null
    for (binding in directBindings) {
      if (!binding.isDirectGraphDeclaration()) {
        return null
      }

      val depth = index.graphDepthOf(binding, queryPlan) ?: return null
      val current = nearest
      if (current == null || depth < current) {
        nearest = depth
      }
    }

    return nearest
  }

  private fun isReplacedBy(contribution: KaBinding, directDepth: Int?): Boolean {
    val contributionDepth = index.graphDepthOf(contribution, queryPlan)
    return isMultibindingReplacedByDirectBinding(contributionDepth, directDepth)
  }

  /**
   * Mirrors the compiler's derived stage after selection. Ambiguity is recorded and the first match
   * is used. A binding an ancestor owns by scope becomes a parent dependency, and the ancestor
   * derives it itself. Otherwise the derivation chain is checked for divergence.
   */
  private fun resolveDerived(
    key: KaTypeKey,
    selection: KaBindingSelection,
    requestingKey: KaTypeKey?,
  ): Set<KaBinding> {
    val binding = selection.bindings.first()
    usedDerived += binding

    if (selection.ambiguousDerivedBindings.isNotEmpty()) {
      ambiguousDerived.putIfAbsent(key, selection.ambiguousDerivedBindings)
      usedDerived += selection.ambiguousDerivedBindings
    }

    val resolved = delegateToParentIfScoped(binding)
    if (resolved !== binding) {
      return setOf(resolved)
    }

    val rejection = checkDerivationChain(key, binding, requestingKey)
    if (rejection != null) {
      divergentDerived[key] = rejection
      return emptySet()
    }

    derivedBindings[key] = binding
    return setOf(binding)
  }

  /**
   * Walks the requester links up from [key] and returns why deriving [key] through [binding] must
   * stop, or null if it can go ahead. Uses the shared [isDivergentDerivation] rule and
   * [MAX_DERIVED_BINDING_DEPTH] like the compiler.
   */
  private fun checkDerivationChain(
    key: KaTypeKey,
    binding: KaBinding,
    requestingKey: KaTypeKey?,
  ): DivergentDerivedBinding? {
    val template = checkNotNull(binding.derivation).template

    // Derived bindings on the chain, nearest requester first.
    val derivedOnChain = mutableListOf<KaBinding>()
    val visited = hashSetOf(key)
    var requester = requestingKey

    while (requester != null) {
      ProgressManager.checkCanceled()
      if (!visited.add(requester)) {
        break
      }

      derivedBindings[requester]?.let(derivedOnChain::add)
      requester = requesterKeys[requester]
    }

    val earlierFromSameTemplate =
      derivedOnChain.filter { it.derivation?.template === template }.asReversed()

    val isDivergent =
      isDivergentDerivation(
        newKey = key.type.identity,
        earlierKeysFromSameProvider = earlierFromSameTemplate.map { it.typeKey.type.identity },
      )

    if (isDivergent) {
      return DivergentDerivedBinding(
        key = key,
        template = template,
        chain = earlierFromSameTemplate.map { it.typeKey } + key,
        reason = DivergentDerivedBinding.Reason.GROWING_KEY,
      )
    }

    // The new binding counts toward the chain's depth too.
    val depth = derivedOnChain.size + 1
    if (depth > MAX_DERIVED_BINDING_DEPTH) {
      return DivergentDerivedBinding(
        key = key,
        template = template,
        chain = derivedOnChain.asReversed().map { it.typeKey } + key,
        reason = DivergentDerivedBinding.Reason.DEPTH_LIMIT,
      )
    }

    return null
  }

  /**
   * Remaps a binding scoped to an ancestor graph onto a dependency on that graph, matching the
   * compiler's child-graph lookup. The ancestor's own seal resolves the binding and its
   * dependencies, so the child only records the parent edge.
   */
  private fun delegateToParentIfScoped(binding: KaBinding): KaBinding {
    val chain = queryContext.graphContext.chain
    if (chain.size < 2) {
      return binding
    }

    // A public parent alias may expose a private implementation without exposing the private key.
    // Resolve that alias entirely in the parent, where its implementation remains visible.
    if (binding is KaBinding.Alias && !binding.isGraphPrivate) {
      val consumedKey = binding.consumedKey
      val belongsToAncestor = !index.isBindingOwnedByCurrentGraph(binding, queryPlan)
      if (
        belongsToAncestor &&
          consumedKey != null &&
          session.hasPrivateAncestorBinding(consumedKey.typeKey, queryContext)
      ) {
        return delegateToParent(binding, chain)
      }
    }

    val scope = binding.scope ?: return binding
    val child = chain.first()
    if (scope in child.scopingAnnotations) {
      return binding
    }
    // A scope matching no graph in the chain stays inline so scope validation reports it here.
    if (chain.none { scope in it.scopingAnnotations }) {
      return binding
    }
    if (binding is KaBinding.Alias && binding.isClassContribution) {
      // The implementation lookup owns a local class alias's lifetime.
      if (index.isBindingOwnedByCurrentGraph(binding, queryPlan)) {
        return binding.copy(scope = null)
      }
    }
    // Everything the child itself declares or wires stays local even when its scope names an
    // ancestor, like the compiler's locally declared keys. Class-derived bindings have no local
    // owner and always delegate by scope.
    val isClassDerived =
      binding is KaBinding.ConstructorInjected || binding is KaBinding.AssistedFactory
    if (!isClassDerived) {
      if (binding.contributionScopes.isNotEmpty()) {
        // Contributions the child aggregates merge into the child.
        if (binding.contributionScopes.any { it in child.scopeKeys }) {
          return binding
        }
      } else {
        val includedContainerKey = binding.includedContainerKey
        if (includedContainerKey != null) {
          // Factory-included containers carry their concrete input key instead of a container ID.
          // Their graph ownership must survive synthetic multibinding element re-keying.
          if (index.isBindingOwnedByCurrentGraph(binding, queryPlan)) {
            return binding
          }
        } else {
          val containerId = binding.containerId
          // A null container means the declaring owner could not be identified, like a local graph
          // class. Treat it as child-owned rather than delegating it upward.
          if (containerId == null || containerId in childLocalContainerIds) {
            return binding
          }
        }
      }
    }
    return delegateToParent(binding, chain)
  }

  private fun delegateToParent(
    binding: KaBinding,
    chain: List<KaGraphDeclaration>,
  ): KaBinding {
    val parentKey = chain[1].graphTypeKey() ?: return binding
    reservedForParent.putIfAbsent(binding.typeKey, binding)
    return parentDependencies.getOrPut(binding.typeKey) {
      KaBinding.GraphDependency(
        pointer = binding.pointer,
        contextualTypeKey = binding.typeKey.canonicalContextKey(),
        ownerKey = parentKey,
        accessorIsSuspend = parentTransitiveSuspend(binding),
        isParentScoped = true,
        multibindingContribution = binding.multibindingContribution,
        mapKey = binding.mapKey,
      )
    }
  }

  /**
   * Whether the delegated binding requires suspend initialization in its owning graph, resolved
   * through the parent context's own lookup so transitive suspend dependencies count.
   */
  private fun parentTransitiveSuspend(binding: KaBinding): Boolean {
    if (binding.isSuspend) {
      return true
    }
    var analysis = parentSuspendAnalysis
    if (analysis == null) {
      if (parentSuspendAnalysisChecked) {
        return false
      }
      parentSuspendAnalysisChecked = true
      analysis = createParentSuspendAnalysis() ?: return false
    }
    if (binding.typeKey.qualifier?.classId == MULTIBINDING_ELEMENT_CLASS_ID) {
      parentSuspendLookup?.registerReservedBinding(binding)
    }
    return binding.typeKey in analysis.analyze(listOf(binding.typeKey))
  }

  private fun createParentSuspendAnalysis(): SuspendBindingAnalysis? {
    val chain = queryContext.graphContext.chain
    val parentPath =
      GraphPath(
        chain.drop(1).map { it.declarationId },
        queryContext.graphContext.dynamicGraph?.id,
      )
    val parentContext = session.findContext(parentPath) ?: return null
    val resolvedParent = resolveParentGraph(parentContext)
    val parent =
      if (resolvedParent != null) {
        resolvedParent
      } else {
        val parentQueryContext = session.queryContext(parentContext) ?: return null
        ParentGraphLookup(session, parentQueryContext, options)
      }
    if (!parent.options.enableSuspendProviders) {
      return null
    }
    val lookup =
      KaBindingLookup(
        parent.session,
        parent.queryContext,
        parent.options,
        resolveParentGraph,
      )
    parentSuspendLookup = lookup
    val analysis = SuspendBindingAnalysis { key, requester ->
      lookup
        .lookup(key.canonicalContextKey(), requester) { _, _ -> }
        .firstOrNull { it.typeKey == key }
    }
    parentSuspendAnalysis = analysis
    return analysis
  }

  /**
   * Direct child creations are kept even when no ordinary accessor requests their keys. The exact
   * child reference distinguishes them from accessors returning a factory and from factory SAMs.
   */
  fun directExtensionBindings(): List<KaBinding.GraphExtension> {
    return queryPlan.generatedBindings.directExtensions()
  }

  /**
   * Builds the multibinding and registers one element binding per contribution. Each element is the
   * contribution re-keyed under a synthetic qualifier, matching the compiler's
   * `@MultibindingElement` key swap. The graph resolves those elements through the multibinding's
   * dependencies rather than inserting them again alongside each collection view.
   */
  private fun synthesizeMultibinding(
    contextKey: KaContextualTypeKey,
    multibindingId: String,
    contributions: List<KaBinding>,
    declarations: List<KaBinding.Multibinding>,
  ): Set<KaBinding> {
    val elementKeys = contributions.map { contribution ->
      val elementId = checkNotNull(contribution.multibindingContribution).elementId
      val qualifier =
        KaAnnotationSnapshot(
          MULTIBINDING_ELEMENT_CLASS_ID,
          listOf(
            Name.identifier("bindingId") to KaAnnotationValueSnapshot.Literal(multibindingId),
            Name.identifier("elementId") to KaAnnotationValueSnapshot.Literal(elementId),
          ),
        )
      val elementKey = contribution.typeKey.copy(qualifier = qualifier)
      // Multibindings can share contributions, like Map<K, V> and Map<K, Provider<V>>. First write
      // wins so both views, and any child reservation, reference the same element node.
      val element =
        syntheticElements.getOrPut(elementKey) {
          delegateToParentIfScoped(contribution.withElementKey(elementKey))
        }
      element.typeKey
    }

    val anchor = declarations.firstOrNull() ?: contributions.firstOrNull()
    val multibinding =
      KaBinding.Multibinding(
        pointer = anchor?.pointer ?: graph.pointer,
        typeKey = contextKey.typeKey,
        contextualTypeKey = contextKey,
        allowEmpty = declarations.any { it.allowEmpty },
        metroMultibindsAnnotation = declarations.singleOrNull()?.metroMultibindsAnnotation,
        sourceBindings = elementKeys,
        isGraphPrivate = declarations.any { it.isGraphPrivate },
      )
    return setOf(multibinding)
  }

  private companion object {
    private val MULTIBINDING_ELEMENT_CLASS_ID = MetroClassIds.multibindingElement
  }
}

/**
 * A derived key the derived stage rejected. [chain] lists the keys that matter for the message,
 * oldest first, ending with [key].
 */
internal class DivergentDerivedBinding(
  val key: KaTypeKey,
  val template: KaBinding,
  val chain: List<KaTypeKey>,
  val reason: Reason,
) {
  enum class Reason {
    GROWING_KEY,
    DEPTH_LIMIT,
  }
}

/** Copies a multibinding contribution under its synthetic element key. */
private fun KaBinding.withElementKey(elementKey: KaTypeKey): KaBinding {
  return when (this) {
    is KaBinding.Provided ->
      KaBinding.Provided(
        pointer = pointer,
        typeKey = elementKey,
        scope = scope,
        implementationName = implementationName,
        multibindingContribution = multibindingContribution,
        mapKey = mapKey,
        originClassId = originClassId,
        containerId = containerId,
        ownerGraphId = ownerGraphId,
        includedContainerKey = includedContainerKey,
        replaces = replaces,
        contributionScopes = contributionScopes,
        priority = priority,
        priorityFromAnvilRank = priorityFromAnvilRank,
        isClassContribution = isClassContribution,
        dependencies = dependencies,
        memberInjectionOwnerIds = memberInjectionOwnerIds,
        isSuspend = isSuspend,
        hintAvailability = hintAvailability,
        isGraphPrivate = isGraphPrivate,
      )
    is KaBinding.Alias -> copy(typeKey = elementKey)
    else -> error("Unexpected multibinding contribution: ${javaClass.simpleName} for $typeKey")
  }
}

/** Copies an alias view while retaining its declaration and implementation dependency. */
private fun KaBinding.Alias.copy(
  typeKey: KaTypeKey = this.typeKey,
  scope: KaAnnotationSnapshot? = this.scope,
): KaBinding.Alias {
  return KaBinding.Alias(
    pointer = pointer,
    typeKey = typeKey,
    consumedKey = consumedKey,
    scope = scope,
    implementationName = implementationName,
    multibindingContribution = multibindingContribution,
    mapKey = mapKey,
    originClassId = originClassId,
    containerId = containerId,
    ownerGraphId = ownerGraphId,
    includedContainerKey = includedContainerKey,
    replaces = replaces,
    contributionScopes = contributionScopes,
    priority = priority,
    priorityFromAnvilRank = priorityFromAnvilRank,
    isClassContribution = isClassContribution,
    hintAvailability = hintAvailability,
    isGraphPrivate = isGraphPrivate,
    derivation = derivation,
    isSynthetic = isSynthetic,
  )
}
