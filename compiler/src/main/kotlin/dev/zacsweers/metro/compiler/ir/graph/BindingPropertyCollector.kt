// Copyright (C) 2025 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.ir.graph

import dev.zacsweers.metro.compiler.IndexedBindingCacheMode
import dev.zacsweers.metro.compiler.MetroIds
import dev.zacsweers.metro.compiler.getAndAdd
import dev.zacsweers.metro.compiler.graph.GraphLifecyclePhase
import dev.zacsweers.metro.compiler.graph.WrappedType
import dev.zacsweers.metro.compiler.indexingEnabled
import dev.zacsweers.metro.compiler.ir.IrContextualTypeKey
import dev.zacsweers.metro.compiler.ir.IrMetroContext
import dev.zacsweers.metro.compiler.ir.IrTypeKey
import dev.zacsweers.metro.compiler.ir.asCanonicalProviderKey
import dev.zacsweers.metro.compiler.ir.canonicalize
import dev.zacsweers.metro.compiler.ir.graph.sharding.ShardBinding
import dev.zacsweers.metro.compiler.ir.toIrType
import dev.zacsweers.metro.compiler.ir.wrapInProvider
import org.jetbrains.kotlin.ir.types.IrType
import org.jetbrains.kotlin.platform.jvm.isJvm

private const val INITIAL_VALUE = 512

/**
 * Computes the set of bindings that must end up in properties.
 *
 * Uses reverse topological order to correctly handle second-order effects: if a binding is in a
 * factory path, its dependencies are accessed as providers and should be counted.
 *
 * A binding is in a "factory path" when its factory is created (either cached in a property or
 * inline). This happens when:
 * 1. The binding has a property (scoped, assisted, or factoryRefCount > 1)
 * 2. The binding is accessed via Provider/Lazy (factoryRefCount > 0)
 *
 * A switching provider calls an injectable constructor directly when it can bypass the factory. Its
 * arguments then use the same access types as an ordinary constructor call.
 *
 * Multibindings are tracked by their [IrContextualTypeKey] (stripped of outer scalar wrappers) to
 * distinguish variants like `Map<K, V>` vs `Map<K, Provider<V>>`, which require different code
 * generation.
 */
internal class BindingPropertyCollector(
  private val metroContext: IrMetroContext,
  private val graph: IrBindingGraph,
  private val sortedKeys: List<IrTypeKey>,
  private val accessors: List<IrContextualTypeKey> = emptyList(),
  private val injectorRoots: List<IrContextualTypeKey> = emptyList(),
  private val extraKeeps: Collection<IrContextualTypeKey> = emptyList(),
  /** Requests served by cached expressions and the dependency each initializer reads. */
  private val cachedRequests: Map<IrContextualTypeKey, IrContextualTypeKey> = emptyMap(),
  private val deferredTypes: Set<IrTypeKey> = emptySet(),
  /** Keys that are reachable from roots, used to filter the init order. */
  private val reachableKeys: Set<IrTypeKey> = emptySet(),
  /** Returns an unchanged parent property that can serve this request. */
  private val reusableBinding: (IrContextualTypeKey) -> BindingProperty? = { null },
  private val tracing: Boolean = false,
) {

  data class CollectedProperty(
    val binding: IrBinding,
    val propertyKind: PropertyKind,
    /** The contextual type key this property was collected for (relevant for multibindings). */
    val contextualTypeKey: IrContextualTypeKey,
    /**
     * Whether this property returns a Provider type. Always true for FIELD properties, and true for
     * GETTER properties when accessed via Provider (e.g., multibindings with factoryRefCount > 0).
     */
    val isProviderType: Boolean = propertyKind == PropertyKind.FIELD,
    /** Shared assisted targets take the position of their first non-deferred factory. */
    val initOrderKey: IrTypeKey = binding.typeKey,
  )

  data class Result(
    val initOrder: List<CollectedProperty>,
    val cachedProviderContextKeys: Set<IrContextualTypeKey>,
    /** Provider conversions that need a field, including adapters for individual map entries. */
    val usedCachedRequests: Set<IrContextualTypeKey>,
    /** A map of providers and a map of values need separate helpers even for the same entries. */
    val chunkedCollections: Set<IrContextualTypeKey>,
  )

  /**
   * Tracks factory reference counts for bindings. [factoryRefCount] is incremented when a binding
   * is accessed in a factory path context (explicit Provider/Lazy or as a dependency of something
   * in a factory path). Multiple references or repeated runtime requests need a cached factory.
   *
   * [scalarRefCount] works the same, just for scalar references. These bindings would then need a
   * property getter for sharing.
   */
  private inner class Node(
    val binding: IrBinding,
    var factoryRefCount: Int = 0,
    /** Whether a factory is requested from code that can run repeatedly after graph creation. */
    var hasRepeatedFactoryAccess: Boolean = false,
    var scalarRefCount: Int = 0,
    /** A scalar request may still pass a provider to a factory that injects members. */
    var hasDirectRead: Boolean = false,
    /** Even one indirect scalar read can require a member-injecting factory. */
    var hasIndirectRead: Boolean = false,
    /** The part of [scalarRefCount] that comes from graph accessors. */
    var accessorScalarRefCount: Int = 0,
    /** An adapter field reads this provider while the graph is being built. */
    var hasEagerAdapter: Boolean = false,
    /** Whether any switching provider reaches this binding through plain value requests. */
    var hasScalarReadFromSwitch: Boolean = false,
    /** The first request points to an earlier node, even when a provider closes a cycle. */
    val consumer: IrContextualTypeKey? = null,
    val requiresProvider: Boolean = false,
  ) {
    // A factory owns the arguments of a constructor with injected members.
    val emitsDirectCall: Boolean
      get() =
        hasDirectRead && (binding !is IrBinding.ConstructorInjected || binding.canBypassFactory())

    /**
     * True when only graph accessors read this binding and they can share code. The first of those
     * accessors holds the binding's code and the others call it, so no shared getter is needed.
     * Tracing needs a separate event for each accessor.
     */
    val isHostedByAccessor: Boolean
      get() {
        if (tracing) {
          return false
        }

        return factoryRefCount == 0 && scalarRefCount == accessorScalarRefCount
      }
  }

  /**
   * Nodes tracked by canonical contextual type key. For regular bindings, this is effectively the
   * type key. For map multibindings, this preserves and distinguishes Map<K, V> from Map<K,
   * Provider<V>>.
   */
  private val nodes = HashMap<IrContextualTypeKey, Node>(INITIAL_VALUE)

  // A small graph can inline the same binding at many argument positions.
  private var dependencyCount = 0
  private val chunkedCollections = mutableSetOf<IrContextualTypeKey>()
  private val indexesProviders =
    metroContext.options.indexingEnabled &&
      metroContext.options.indexedBindingCache == IndexedBindingCacheMode.ALL
  private var inlineFactoryInputs: Set<IrTypeKey> = emptySet()

  /**
   * For map multibindings, tracks which contextual variants have been accessed. This allows us to
   * generate separate properties for Map<K, V> vs Map<K, Provider<V>>. Set multibindings don't need
   * this distinction since they don't have provider value variants.
   */
  private val mapMultibindingContextKeys = HashMap<IrTypeKey, MutableSet<IrContextualTypeKey>>()

  /** Child graph property requests indexed by their canonical binding key. */
  private val reservedContextKeysByType = graph.reservedContextKeys().groupBy { it.typeKey }

  /**
   * Targets of the `@Binds` aliases that child graphs read from this graph. A child can't build an
   * alias's `@GraphPrivate` source, so it reads the target's property here.
   */
  private val childReadAliasTargets: Set<IrTypeKey> = buildSet {
    for (key in reservedContextKeysByType.keys) {
      if (graph.findBinding(key) !is IrBinding.Alias) {
        continue
      }
      val target = graph.findAliasTarget(key) ?: continue
      // Bound instances already have an instance field.
      if (target !is IrBinding.BoundInstance) {
        add(target.typeKey)
      }
    }
  }

  /** Only factories that use an ordinary delegate can share its field. */
  private val assistedTargetsByFactory = mutableMapOf<IrTypeKey, IrBinding.ConstructorInjected>()

  /** Discount synthetic reservations only when every child can read the value directly. */
  fun onlyValueReads(key: IrContextualTypeKey): Boolean {
    val node = nodes[key] ?: return false
    val type = key.typeKey
    if (node.hasIndirectRead || type in childReadAliasTargets) {
      return false
    }
    if (graph.mayNeedProvider(type)) {
      return false
    }

    val reservations = reservedContextKeysByType[type].orEmpty()
    return node.factoryRefCount == reservations.count { it.requiresProviderInstance }
  }

  /**
   * Whether a provider requested repeatedly gets its own property. Forced getters build a new
   * provider on every call, so they skip this and inline single-site providers instead.
   */
  private val cachesRepeatedFactoryAccess = !metroContext.options.forceProviderGetters

  /**
   * Inline collections run inside the consumer's initializer. Follow only that path after depth
   * limiting has selected the final getters. A switching provider can construct its value directly
   * even when the graph stores it in a provider field.
   */
  fun collectionUse(
    key: IrContextualTypeKey,
    properties: Map<IrContextualTypeKey, ShardBinding>,
  ): CollectionUse {
    var current = key
    var usesFactory: Boolean? = null

    while (current !in properties) {
      val node = nodes.getValue(current)
      val consumer =
        node.consumer ?: return CollectionUse(null, usesFactory ?: node.requiresProvider)

      // A wrapper or factory parameter fixes how its argument is built. Other inlined arguments
      // use their caller's access type.
      if (usesFactory == null) {
        val caller = nodes[consumer]?.binding
        usesFactory =
          when {
            caller is IrBinding.CustomWrapper -> false
            node.requiresProvider -> true
            caller is IrBinding.ConstructorInjected && !caller.canBypassFactory() -> true
            caller is IrBinding.AssistedFactory -> true
            caller is IrBinding.MembersInjected -> true
            caller is IrBinding.Multibinding && consumer.isMapLazy -> true
            else -> null
          }
      }

      current = consumer
    }

    val property = properties.getValue(current)
    val provider = property.contextKey.isWrapped && property.switchingId == null
    return CollectionUse(property, usesFactory ?: provider)
  }

  class CollectionUse(val property: ShardBinding?, val usesFactory: Boolean)

  /** Only count a converted provider once, when its field is first requested. */
  private val usedCachedRequests = mutableSetOf<IrContextualTypeKey>()

  /** A direct map reads each provider from the graph. A map factory stores the entries itself. */
  private fun storesProviderMap(node: Node, contextKey: IrContextualTypeKey): Boolean {
    val binding = node.binding as? IrBinding.Multibinding ?: return false
    if (binding.sourceBindings.isEmpty()) {
      return false
    }

    val value = contextKey.wrappedType.findMapValueType()
    if (value !is WrappedType.Provider) {
      return value is WrappedType.SuspendProvider
    }

    // The map factory owns the wrappers for function and lazy entries.
    val wrapsEntry =
      value.providerType == MetroIds.ClassIds.function0 || value.innerType is WrappedType.Lazy
    return wrapsEntry || node.factoryRefCount > 0
  }

  /**
   * Plain included accessors share a provider class when ordinary factories need their values. This
   * applies with or without switching providers.
   */
  private fun usesSharedAccessorProvider(binding: IrBinding): Boolean {
    if (binding !is IrBinding.GraphDependency) {
      return false
    }
    val isLocalAccessor = binding.getter != null && binding.token == null
    return isLocalAccessor && !binding.contextualTypeKey.isWrapped
  }

  /**
   * Determines if a binding is eligible for switching-provider dispatch. Returns true only for
   * FIELD properties that can be lazily instantiated via the switching provider pattern.
   *
   * Note: Deferred types (used for cycle-breaking) are eligible. While they use a delegate factory
   * for the initial field value, the setDelegate call will use the appropriate switching provider
   * when a switchingId is assigned.
   */
  fun shouldUseSwitchingProvider(binding: IrBinding, propertyKind: PropertyKind): Boolean {
    if (propertyKind != PropertyKind.FIELD) {
      return false
    }
    if (usesSharedAccessorProvider(binding)) {
      return true
    }
    if (!metroContext.options.enableSwitchingProviders) {
      return false
    }

    return when (binding) {
      // These use specialized initialization, not switching providers
      is BoundInstance,
      is GraphDependency,
      is Alias,
      is Absent,
      is GraphExtension,
      // Multibindings use specialized collection factories.
      is Multibinding,
      // Object classes cannot be scoped and are never stored in provider fields
      is ObjectClass,
      is GraphExtensionFactory -> false

      // Assisted inject factories do not implement Provider
      is ConstructorInjected if binding.isAssisted -> false

      // These can use switching providers
      is AssistedFactory,
      is MembersInjected,
      is CustomWrapper -> true

      // A parent's provider can capture other factories. None of them should retain the child
      // when the parent can supply the same binding and dependencies.
      is ConstructorInjected,
      is Provided -> !graph.canBuildInParent(binding.typeKey)
    }
  }

  private fun IrBinding.nodeKey(): IrContextualTypeKey =
    when {
      // Match the map value wrappers that markAccess preserved on the request.
      isDirectMap -> context(metroContext) { declaredMapType().canonicalize() }

      // Graph dependency accessors may declare a wrapper type that differs from the
      // binding's canonical key. Collection and lookup use the canonical key. markAccess
      // checks whether the declared value can pass through unchanged.
      this is IrBinding.GraphDependency ->
        context(metroContext) { contextualTypeKey.canonicalize() }

      else -> contextualTypeKey
    }

  /**
   * Returns the slot this binding can use, or null if it needs its own field. Only scoped bindings
   * can share the cache. A cycle delegate still needs a field for setDelegate().
   */
  fun cacheSlotKind(property: ShardBinding): CacheSlot.Kind? {
    if (!property.isScoped || property.isDeferred) {
      return null
    }

    // A child graph needs a stable property to read even when it requests an alias.
    val key = property.typeKey
    if (key in reservedContextKeysByType || key in childReadAliasTargets) {
      return null
    }

    // Keep the entry provider that a set or map factory uses for a scoped @Provides contribution.
    val binding = property.binding
    if (binding is IrBinding.Provided && binding.isIntoMultibinding) {
      return null
    }

    // An adapter already needs the provider at startup. Keep its field even in a mixed switch.
    val node = nodes[binding.nodeKey()] ?: return null
    if (node.hasEagerAdapter) {
      return null
    }

    // An inline factory can take a provider even when its constructor takes a plain value.
    val valueOnly = node.scalarRefCount > 0 && node.factoryRefCount == 0
    return when {
      valueOnly && key !in inlineFactoryInputs -> CacheSlot.Kind.VALUE
      indexesProviders -> CacheSlot.Kind.PROVIDER
      else -> null
    }
  }

  /**
   * Finds the providers that stored factories and graph init callbacks request at startup. Check
   * the final fields because sharding can inline a shared assisted target.
   */
  fun eagerProviderInputs(
    shards: List<List<ShardBinding>>,
    callbacks: List<LifecycleCallback>,
  ): Set<IrTypeKey> {
    if (!indexesProviders) {
      return emptySet()
    }

    val providers = ArrayDeque<IrContextualTypeKey>()
    val fields = mutableSetOf<IrTypeKey>()
    for (shard in shards) {
      for (property in shard) {
        if (property.propertyKind != PropertyKind.FIELD || property.isConvertedProvider) {
          continue
        }

        fields += property.typeKey
        if (!shouldUseSwitchingProvider(property.binding, property.propertyKind)) {
          providers.addAll(property.binding.providerInputs)
        }
      }
    }

    // Resolve plain callback arguments first. They can invoke a provider that a factory holds.
    val values = ArrayDeque<IrContextualTypeKey>()
    for (callback in callbacks) {
      if (callback.phase == GraphLifecyclePhase.INIT) {
        callback.parameters.mapTo(values) { it.key }
      }
    }

    val eager = mutableSetOf<IrTypeKey>()
    while (values.isNotEmpty()) {
      val request = values.removeFirst()
      if (request.requiresProviderInstance) {
        providers.add(request)
        continue
      }

      val binding = graph.findAliasTarget(request.typeKey) ?: continue
      if (eager.add(binding.typeKey)) {
        values.addAll(binding.dependencies)
      }
    }

    // A stored switching provider reads its inputs only when called.
    return collectProviderInputs(providers, eager) { it.typeKey in fields }
  }

  /**
   * Some inline expressions need providers after we've counted references. Changing the counts
   * would force unscoped inputs into fields too. Follow the factories to the providers they read.
   */
  private fun collectInlineFactoryInputs(
    properties: Map<IrContextualTypeKey, CollectedProperty>,
  ): Set<IrTypeKey> {
    val inputs = ArrayDeque<IrContextualTypeKey>()
    for (node in nodes.values) {
      val binding = node.binding

      // Constructors with injected members use their factory even for a value request.
      val usesFactory = binding is IrBinding.ConstructorInjected && !binding.canBypassFactory()

      // Tracing builds even a plain set or map through a factory so it can trace each entry.
      val tracesEntries = tracing && binding is IrBinding.Multibinding
      if (usesFactory || tracesEntries) {
        inputs.addAll(binding.dependencies)
      }
    }

    // Depth limiting can add a suspend provider getter after we count references.
    for (property in properties.values) {
      if (property.propertyKind == PropertyKind.GETTER && property.isProviderType) {
        inputs.addAll(property.binding.providerInputs)
      }
    }

    // A value getter can't supply the provider a factory takes.
    return collectProviderInputs(inputs) { properties[it.nodeKey()]?.isProviderType == true }
  }

  /** Follow inline factory arguments until the graph can supply a provider directly. */
  private inline fun collectProviderInputs(
    inputs: ArrayDeque<IrContextualTypeKey>,
    visited: MutableSet<IrTypeKey> = mutableSetOf(),
    hasProvider: (IrBinding) -> Boolean,
  ): Set<IrTypeKey> {
    while (inputs.isNotEmpty()) {
      val binding = graph.findAliasTarget(inputs.removeFirst().typeKey) ?: continue
      if (!visited.add(binding.typeKey) || hasProvider(binding)) {
        continue
      }

      inputs.addAll(binding.providerInputs)
    }

    return visited
  }

  // A provider of Optional<T> reads T directly when called.
  private val IrBinding.providerInputs: List<IrContextualTypeKey>
    get() =
      when (this) {
        is IrBinding.CustomWrapper -> emptyList()
        else -> dependencies
      }

  private val IrBinding.isSuspendInGraph: Boolean
    get() = isSuspend || graph.isTransitivelySuspend(typeKey)

  // Create getters for multi-use refcounts _unless_ they have no dependencies
  private fun IrBinding.isSimpleBinding(): Boolean {
    return when (dependencies.size) {
      0 -> true
      // If it's a single parameter but the parameter is just the dispatch receiver, it's simple.
      // This is cases like a simple graph dependency or provides declaration.
      1 -> {
        when (this) {
          is GraphDependency -> true
          !is Provided -> false
          else -> parameters.dispatchReceiverParameter != null
        }
      }
      else -> false
    }
  }

  fun collect(): Result {
    val keysWithBackingProperties = mutableMapOf<IrContextualTypeKey, CollectedProperty>()

    // A direct map of providers counts its entries when we visit the map.
    for (contextKey in accessors) {
      markAccess(contextKey, isFactory = contextKey.requiresProviderInstance, isAccessor = true)
    }

    // An inject(target) function calls each member's injection method directly. It reads all the
    // inputs itself, including inherited ones. A MembersInjector<T> accessor also needs providers
    // for those same inputs.
    for (key in injectorRoots) {
      val injector = graph.requireBinding(key) as IrBinding.MembersInjected

      for (parameter in injector.parameters.nonDispatchParameters) {
        if (parameter.isAssisted) {
          continue
        }

        val dependency = parameter.contextualTypeKey
        markAccess(dependency, isFactory = dependency.requiresProviderInstance)
      }
    }

    for (contextKey in extraKeeps) {
      val cachedRequest = cachedRequests[contextKey]
      if (cachedRequest != null) {
        markCachedRequest(contextKey)
      }
      val keptKey = cachedRequest ?: contextKey
      markAccess(keptKey, isFactory = keptKey.requiresProviderInstance)
    }

    // Deferred types are visited in both passes below. A node that's processed twice marks its
    // dependencies twice and inflates their ref counts, so each one is processed once.
    val processedContextKeys = HashSet<IrContextualTypeKey>()

    fun processOnce(binding: IrBinding, contextKey: IrContextualTypeKey) {
      if (processedContextKeys.add(contextKey)) {
        processBindingNode(binding, contextKey, keysWithBackingProperties)
      }
    }

    fun visitKeys(keys: Collection<IrTypeKey>) {
      for (key in keys) {
        val binding = graph.findBinding(key) ?: continue

        // Skip alias bindings for refcount and dependency processing
        val shouldSkip = binding is IrBinding.Alias
        if (shouldSkip) {
          continue
        }

        // For map multibindings, process each contextual variant that was accessed
        if (binding is IrBinding.Multibinding) {
          if (binding.isSet) {
            // Set multibindings use a simple contextual key (no provider value variants)
            processOnce(binding, binding.contextualTypeKey)
          } else {
            // Map multibindings may have multiple variants (Map<K, V> vs Map<K, Provider<V>>)
            val variants = mapMultibindingContextKeys[key]
            if (variants.isNullOrEmpty()) {
              // Nothing else depends on this multibinding, just process it plainly with no variants
              processOnce(binding, binding.contextualTypeKey)
            } else {
              for (contextKey in variants) {
                processOnce(binding, contextKey)
              }
            }
          }
        } else {
          processOnce(binding, binding.nodeKey())
        }
      }
    }

    // Visit deferred types first. They sort before the cycle members that depend on them, so the
    // reverse pass would reach them too late to count their references to those members. They
    // always get a field, so their own ref counts don't need to be final yet.
    visitKeys(deferredTypes)

    // Single pass in reverse topological order (dependents before dependencies).
    // When we process a binding, all its dependents have already been processed,
    // so its factoryRefCount is finalized. Nodes are created lazily via getOrPut - either
    // here during iteration or earlier via markAccess when a dependent marks this binding as a
    // factory access.
    visitKeys(sortedKeys.asReversed())

    val maxInlineBindingDepth = metroContext.options.maxInlineBindingDepth
    // A traced constructor inlines about 300 bytes of span and metadata handling.
    val callSize =
      if (metroContext.options.enableRuntimeTracing) {
        38
      } else {
        1
      }

    val maxInlineBindingSize = metroContext.options.directBindingSize(metroContext.platform.isJvm())

    // Each scalar argument may need a provider invocation.
    val mayBeWide = 2 * dependencyCount + reachableKeys.size > maxInlineBindingSize / callSize
    if (reachableKeys.size >= maxInlineBindingDepth || mayBeWide) {
      BindingExpressionDepthLimiter(
          graph = graph,
          sortedKeys = sortedKeys,
          reachableKeys = reachableKeys,
          properties = keysWithBackingProperties,
          maxInlineBindingDepth = maxInlineBindingDepth,
          maxInlineBindingSize = maxInlineBindingSize,
          callSize = callSize,
          emitsDirectCall = { nodes[it]?.emitsDirectCall == true },
          requiresProviderGetter = { contextKey ->
            val node = nodes[contextKey]
            node != null && node.factoryRefCount > 0 && node.scalarRefCount == 0
          },
        )
        .limitDepth()
    }

    if (metroContext.options.indexingEnabled) {
      inlineFactoryInputs = collectInlineFactoryInputs(keysWithBackingProperties)
    }

    val targetCounts =
      assistedTargetsByFactory.values.groupingBy { it.typeKey }.eachCountTo(mutableMapOf())

    // Multibindings can have several contextual variants for the same key.
    val collectedTypeKeys = keysWithBackingProperties.entries.groupBy { it.key.typeKey }
    val orderedProperties =
      buildList(keysWithBackingProperties.size) {
        for (key in sortedKeys) {
          if (key !in reachableKeys) {
            continue
          }

          // The factory depends on the target's inputs. Its own initializer can read the target.
          // A deferred factory installs a placeholder that the target itself may need.
          // It can read the shared target later in setDelegate().
          val target = assistedTargetsByFactory[key]?.takeUnless { key in deferredTypes }
          if (target != null && (targetCounts.remove(target.typeKey) ?: 0) > 1) {
            val property =
              CollectedProperty(
                binding = target,
                propertyKind = PropertyKind.FIELD,
                contextualTypeKey = target.contextualTypeKey,
                isProviderType = false,
                initOrderKey = key,
              )
            keysWithBackingProperties[target.contextualTypeKey] = property
            add(property)
          }

          collectedTypeKeys[key]?.forEach { [_, prop] -> add(prop) }
        }
      }

    val cachedProviderContextKeys =
      keysWithBackingProperties.values
        .asSequence()
        .filter { it.propertyKind == PropertyKind.FIELD }
        .mapTo(mutableSetOf()) { it.contextualTypeKey }

    return Result(
      initOrder = orderedProperties,
      cachedProviderContextKeys = cachedProviderContextKeys,
      usedCachedRequests = usedCachedRequests,
      chunkedCollections = chunkedCollections,
    )
  }

  /**
   * Process a single binding node, determining if it needs a property and marking its dependencies.
   */
  private fun processBindingNode(
    binding: IrBinding,
    contextKey: IrContextualTypeKey,
    keysWithBackingProperties: MutableMap<IrContextualTypeKey, CollectedProperty>,
  ) {
    // A direct map may already have reserved a field for this entry.
    val hasProperty = contextKey in keysWithBackingProperties
    if (!hasProperty && reusableBinding(contextKey) != null) {
      return
    }

    // Dependencies of a reused parent binding are left unreferenced here.
    val isDeferred = binding.typeKey in deferredTypes
    if (contextKey !in nodes && !isDeferred) {
      return
    }
    val node = nodes.getOrPut(contextKey) { Node(binding) }
    dependencyCount += binding.dependencies.size

    if (binding is IrBinding.Multibinding && binding.needsChunks(metroContext.options)) {
      chunkedCollections += contextKey
    }

    if (binding is IrBinding.AssistedFactory && !graph.needsSuspendImpl(binding)) {
      assistedTargetsByFactory[binding.typeKey] = binding.targetBinding
    }

    // Graph extensions should never have FIELD properties - they're always scalar getters or
    // inlined. If Provider access is needed, the getter call gets wrapped in InstanceFactory.
    val isGraphExtension = binding is IrBinding.GraphExtension

    // Check known property type (applies to all bindings including aliases)
    val knownPropertyType = knownPropertyType(binding, node, contextKey)
    if (knownPropertyType != null && !hasProperty) {
      val isField = knownPropertyType == PropertyKind.FIELD
      // Assisted-injected types are never factories
      val isAssistedInject = binding is IrBinding.ConstructorInjected && binding.isAssisted
      val isProviderType =
        (isField && !isAssistedInject) ||
          // For multibindings with factory refs, the property returns a Provider type
          (binding is IrBinding.Multibinding && node.factoryRefCount > 0)

      val propertyKind =
        if (isField && isProviderType) {
          providerPropertyKind(node, contextKey)
        } else {
          knownPropertyType
        }

      keysWithBackingProperties[contextKey] =
        CollectedProperty(binding, propertyKind, contextKey, isProviderType)
      // Still process dependencies even for known property types
    }

    // refcounts are finalized - check if we need a property to cache the factory
    if (contextKey !in keysWithBackingProperties) {
      // A single provider site can run repeatedly through an accessor or an unscoped consumer.
      // Cache its factory so those calls reuse it.
      val sharesFactory = node.factoryRefCount > 1 || node.hasRepeatedFactoryAccess
      val hasMixedAccess = node.factoryRefCount > 0 && node.scalarRefCount > 0
      val sharesComputedBinding = hasMixedAccess && binding !is IrBinding.BoundInstance
      val needsFactoryField = sharesFactory || sharesComputedBinding
      val useField = !isGraphExtension && needsFactoryField
      // A child reads this through an alias, so it needs a getter even with no other reader.
      val servesChildAlias = binding.typeKey in childReadAliasTargets

      // For graph extensions, convert factory refs to scalar refs for the purpose of deciding
      // whether to create a getter property
      val effectiveScalarRefCount =
        if (isGraphExtension) node.scalarRefCount + node.factoryRefCount else node.scalarRefCount

      fun needsSharedGetter(): Boolean {
        // A child reservation needs another scalar read to share construction.
        if (effectiveScalarRefCount == 0) {
          return false
        }
        val isReadMoreThanOnce = effectiveScalarRefCount > 1
        // The first accessor holds the code and the others call it.
        val accessorHoldsCode = node.isHostedByAccessor && !isGraphExtension
        val isSharedLocally = isReadMoreThanOnce && !accessorHoldsCode
        // Child graphs can't call this graph's accessors, so they need a getter to reuse.
        val isReservedByChild = graph.hasReservedKey(binding.typeKey)
        val isShared = isSharedLocally || isReservedByChild
        return isShared && !node.binding.isSimpleBinding()
      }

      if (useField) {
        // For bound instances, the scalar instance field is created separately by IrGraphGenerator.
        // The collected FIELD here represents the cached provider wrapper, so expose it under the
        // provider context key that the generator should cache.
        val propertyContextKey =
          if (binding is IrBinding.BoundInstance) {
            context(metroContext) { contextKey.wrapInProvider() }
          } else {
            contextKey
          }
        val propertyKind = providerPropertyKind(node, contextKey)
        keysWithBackingProperties[propertyContextKey] =
          CollectedProperty(
            binding,
            propertyKind,
            propertyContextKey,
            isProviderType = true,
          )
      } else if (needsSharedGetter() || servesChildAlias) {
        if (binding.isSuspendInGraph) {
          // The property returns a SuspendProvider so each consumer can await it.
          val propertyKind = providerPropertyKind(node, contextKey)
          keysWithBackingProperties[contextKey] =
            CollectedProperty(
              binding,
              propertyKind,
              contextKey,
              isProviderType = true,
            )
        } else {
          keysWithBackingProperties[contextKey] =
            CollectedProperty(binding, PropertyKind.GETTER, contextKey)
        }
      }
    }

    val property = keysWithBackingProperties[contextKey]
    val hasFieldProperty = property?.propertyKind == PropertyKind.FIELD
    val hasProviderProperty = hasFieldProperty || property?.isProviderType == true
    val hasProviderAccess = hasProviderProperty || node.factoryRefCount > 0
    if (binding is IrBinding.Multibinding && !hasProviderAccess) {
      val value = contextKey.wrappedType.findMapValueType()
      if (value is WrappedType.Provider) {
        context(metroContext) { markMapEntryProviders(binding, value, keysWithBackingProperties) }
        return
      }
    }

    val hasMapProviders = contextKey.isMapProvider || contextKey.isMapSuspendProvider
    val hasDeferredMapValues = hasMapProviders || contextKey.isMapLazy
    val switches = hasFieldProperty && shouldUseSwitchingProvider(binding, PropertyKind.FIELD)
    val readsValueFromSwitch = node.hasScalarReadFromSwitch && !hasProviderAccess
    val inSwitchPath = switches || readsValueFromSwitch
    val inFactoryPath =
      when {
        // Extensions read their parent directly. InstanceFactory wraps the getter on demand.
        isGraphExtension -> false
        // The provider wraps the call that constructs the optional.
        binding is IrBinding.CustomWrapper -> false
        // A shared accessor provider reads its included instance directly.
        usesSharedAccessorProvider(binding) -> false
        binding is IrBinding.MembersInjected -> true
        // The switch passes values to both the @Provides method and its newInstance helper.
        binding is IrBinding.Provided && switches -> false
        // Cache factory inputs even when a switch reaches the factory through direct calls.
        // A graph with only plain value requests can still construct those inputs on demand.
        binding is IrBinding.ConstructorInjected && inSwitchPath -> !binding.canBypassFactory()
        else -> hasProviderAccess || hasDeferredMapValues
      }

    // Count provider and lazy requests, plus the provider arguments to factory.create().
    // Each supertype injector counts its own dependencies.
    val supertypeDependencies =
      if (binding is IrBinding.MembersInjected) binding.supertypeDependencies else emptySet()

    // Inline factories and subtype injectors take the member inputs directly.
    val implicitInjectorKeys =
      when (binding) {
        is IrBinding.MembersInjected -> binding.supertypeMembersInjectorKeys
        is IrBinding.ConstructorInjected if !hasProviderAccess -> binding.injectedMembers
        else -> emptySet()
      }

    // A typed getter or switch can emit a call even when no accessor reads it directly.
    if (switches || property?.isProviderType == false) {
      node.hasDirectRead = true
    }
    val directArguments = node.emitsDirectCall

    val hasOnlyFactoryAccess = node.factoryRefCount > 0 && node.scalarRefCount == 0
    val factoryCreatedAtInitialization = hasOnlyFactoryAccess && !node.hasRepeatedFactoryAccess
    val dependenciesCreatedAtInitialization = hasFieldProperty || factoryCreatedAtInitialization

    for (dependency in binding.dependencies) {
      // Skip dependencies covered by supertype injectors
      if (dependency in supertypeDependencies) {
        continue
      }

      val needsFactory = inFactoryPath || dependency.requiresProviderInstance

      // An assisted factory captures the target's providers once. Inlining single-use inputs
      // avoids retaining the graph through a switching provider for each input.
      val mayRepeatProviderRead =
        dependency.requiresProviderInstance && binding !is IrBinding.AssistedFactory
      val switchingProviderRequestsDependency =
        mayRepeatProviderRead &&
          shouldUseSwitchingProvider(binding, providerPropertyKind(node, contextKey))
      val hasDefaultFactoryArgument = inFactoryPath && dependency.hasDefault
      val usesCanonicalArgument = hasDefaultFactoryArgument && !switchingProviderRequestsDependency
      val dependencyKey =
        if (usesCanonicalArgument) {
          cachedRequests[dependency] ?: dependency
        } else {
          dependency
        }
      markAccess(
        dependencyKey,
        consumer = contextKey,
        isFactory = needsFactory && dependency !in implicitInjectorKeys,
        isRepeated = !dependenciesCreatedAtInitialization || switchingProviderRequestsDependency,
        fromSwitch = inSwitchPath,
        directRead = directArguments,
      )
    }
  }

  context(metro: IrMetroContext)
  private fun markMapEntryProviders(
    binding: IrBinding.Multibinding,
    value: WrappedType.Provider<IrType>,
    properties: MutableMap<IrContextualTypeKey, CollectedProperty>,
  ) {
    // All entries have the same provider type. Check once whether it needs an interop adapter.
    val first = binding.dependencies.firstOrNull() ?: return
    val provider = IrContextualTypeKey(first.typeKey, value, rawType = value.toIrType())
    val convert = metro.metroSymbols.providerTypeConverter.needsCachedConversion(provider)

    for (entry in binding.dependencies) {
      if (convert) {
        markCachedRequest(provider.withIrTypeKey(entry.typeKey), entry.wrapInProvider())
        continue
      }

      // Wrapping an ancestor's getter on every read would create a new provider each time.
      val inherited = reusableBinding(entry)
      val inheritsProvider = inherited?.storedKey?.isWrappedInProvider == true
      if (inheritsProvider && inherited.property.backingField != null) {
        continue
      }

      // Keep the provider under the entry key even when @Binds points to a graph input.
      val source = graph.requireBinding(entry)
      properties[entry] = CollectedProperty(source, PropertyKind.FIELD, entry)

      // For @Binds the entry field builds the target's provider in its own shard.
      val consumer = entry.takeIf { source is IrBinding.Alias }
      markAccess(entry, isFactory = true, isRepeated = false, consumer = consumer)
    }
  }

  private fun providerPropertyKind(
    node: Node,
    contextKey: IrContextualTypeKey,
  ): PropertyKind {
    if (!metroContext.options.forceProviderGetters) {
      return PropertyKind.FIELD
    }

    if (storesProviderMap(node, contextKey)) {
      return PropertyKind.FIELD
    }

    val binding = node.binding
    val requiresStorage = binding.requiresMemoizedProvider() || binding.typeKey in deferredTypes
    val isAssistedTarget = binding is IrBinding.ConstructorInjected && binding.isAssisted
    return if (requiresStorage || isAssistedTarget) {
      PropertyKind.FIELD
    } else {
      PropertyKind.GETTER
    }
  }

  /**
   * Returns the property type for bindings that statically require properties, or null if the
   * binding's property requirement depends on refcount.
   */
  private fun knownPropertyType(
    binding: IrBinding,
    node: Node,
    contextKey: IrContextualTypeKey,
  ): PropertyKind? {
    val key = binding.typeKey

    // Deferred types always end up in DelegateFactory fields
    if (key in deferredTypes) return PropertyKind.FIELD

    // Scoped bindings need DoubleCheck. Assisted factories reuse the provider from Impl.create()
    // or memoize the result of the switch. Shared targets have their own MetroFactory field.
    if (binding.requiresMemoizedProvider()) {
      return PropertyKind.FIELD
    }

    return when (binding) {
      is GraphDependency if (binding.token == null) -> {
        // Child graphs read the shared provider too, so their provider requests need no lambdas.
        val hasProviderReader = node.factoryRefCount > 0 || graph.hasReservedKey(key)
        val needsAccessorProvider = usesSharedAccessorProvider(binding) && hasProviderReader
        if (needsAccessorProvider) {
          PropertyKind.FIELD
        } else {
          graphDependencyPropertyKind(binding)
        }
      }
      // Cache shared multibinding providers while keeping scalar collections fresh.
      is Multibinding if binding.sourceBindings.isNotEmpty() -> {
        if (storesProviderMap(node, contextKey)) {
          return PropertyKind.FIELD
        }

        val sharesFactory = node.factoryRefCount > 1 || node.hasRepeatedFactoryAccess
        val hasMixedAccess = node.factoryRefCount > 0 && node.scalarRefCount > 0
        if (sharesFactory || hasMixedAccess) {
          return PropertyKind.FIELD
        }
        val isShared = node.factoryRefCount + node.scalarRefCount > 1 && !node.isHostedByAccessor
        // A large collection gets its own getter even with one reader. Inlining it could push a
        // reader like an init chunk or switching branch past method size limits. A lone accessor
        // reader already holds the code in its own method.
        val isLarge = binding.sourceBindings.size > metroContext.options.multibindingGetterThreshold
        val keepsGetterForSize = isLarge && !node.isHostedByAccessor
        val isReservedByChild = graph.hasReservedKey(key)
        if (isShared || keepsGetterForSize || isReservedByChild) {
          PropertyKind.GETTER
        } else {
          null
        }
      }
      // Graph extensions used by child graphs need getter properties so children can resolve
      // their property access tokens. Graph extensions are "simple" bindings (0 dependencies)
      // so they wouldn't otherwise get properties via refcount logic.
      is GraphExtension if graph.hasReservedKey(key) -> PropertyKind.GETTER
      else -> null
    }
  }

  /** Returns the property required to expose a local graph dependency to a child graph. */
  private fun graphDependencyPropertyKind(binding: IrBinding.GraphDependency): PropertyKind? {
    val reservedKeys = reservedContextKeysByType[binding.typeKey] ?: return null
    val needsField = reservedKeys.any { reservedKey ->
      reservedKey.requiresProviderInstance || !binding.canPassThrough(reservedKey)
    }
    return if (needsField) PropertyKind.FIELD else PropertyKind.GETTER
  }

  /** A converted accessor such as Provider<Lazy<T>> can also capture a provider at startup. */
  private fun Node.needsEagerAdapter(
    request: IrContextualTypeKey,
    canonicalKey: IrContextualTypeKey,
  ): Boolean {
    if (!indexesProviders || metroContext.options.forceProviderGetters) {
      return false
    }

    val requested = request.wrappedType as? WrappedType.Provider ?: return false

    // An accessor like () -> suspend () -> T wraps a stored SuspendProvider on demand.
    if (graph.isSuspend(binding, canonicalKey)) {
      return false
    }

    return context(metroContext) {
      val storedKey = canonicalKey.asCanonicalProviderKey(usesSuspendProvider = false)
      requested.needsAccessorAdapter(storedKey, request.toIrType())
    }
  }

  /**
   * Marks an access to a binding, tracking refcounts by canonical contextual type key. For map
   * multibindings, also records the contextual variant for later processing.
   */
  private fun markAccess(
    contextualTypeKey: IrContextualTypeKey,
    isFactory: Boolean,
    isAccessor: Boolean = false,
    isRepeated: Boolean = true,
    consumer: IrContextualTypeKey? = null,
    fromSwitch: Boolean = false,
    forAdapter: Boolean = false,
    directRead: Boolean = true,
  ) {
    if (contextualTypeKey in cachedRequests) {
      markCachedRequest(contextualTypeKey)
      return
    }
    val binding = graph.requireBinding(contextualTypeKey)

    // For aliases, resolve to the final target and mark that instead.
    val targetBinding =
      if (binding is IrBinding.Alias) {
        graph.findAliasTarget(binding.typeKey) ?: return
      } else {
        binding
      }

    // Strip every outer scalar wrapper from the requested key while preserving inner structure
    // such as Map<K, Provider<V>>.
    val canonicalKey =
      context(metroContext) {
        contextualTypeKey.canonicalize().withIrTypeKey(targetBinding.typeKey)
      }
    val graphDependency = targetBinding as? IrBinding.GraphDependency
    val localGraphDependency = if (graphDependency?.token == null) graphDependency else null
    val canPassThrough = localGraphDependency?.canPassThrough(contextualTypeKey) == true
    val needsAccessorProvider = isFactory && usesSharedAccessorProvider(targetBinding)
    // A Lazy accessor's handle is cached so its value is computed once. A Provider accessor can be
    // read again on each access, so it's counted like any other binding.
    val flattensDeferredGraphAccessor =
      localGraphDependency?.contextualTypeKey?.isDeferrable == true &&
        !canPassThrough &&
        localGraphDependency.contextualTypeKey.wrappedType !is WrappedType.Provider

    // For map multibindings, track the contextual variant
    if (targetBinding is IrBinding.Multibinding && !targetBinding.isSet) {
      mapMultibindingContextKeys.getAndAdd(targetBinding.typeKey, canonicalKey)
    }

    // Create node lazily if needed (the target may not have been processed yet in reverse order)
    nodes
      .getOrPut(canonicalKey) {
        Node(
          binding = targetBinding,
          consumer = consumer,
          requiresProvider = contextualTypeKey.requiresProviderInstance,
        )
      }
      .apply {
        val adaptsAccessor = isAccessor && needsEagerAdapter(contextualTypeKey, canonicalKey)
        if (forAdapter || adaptsAccessor) {
          hasEagerAdapter = true
        }

        when {
          // Factory parameters need a provider even when their source parameter declares a value.
          needsAccessorProvider -> factoryRefCount++
          // Exact graph accessor values bypass generated properties.
          canPassThrough -> Unit
          // Flattening a deferred accessor reads its provider handle and initializes its scalar
          // value. Counting both lets the normal mixed-access rule select a provider field.
          flattensDeferredGraphAccessor -> {
            factoryRefCount++
            scalarRefCount++
          }
          isFactory -> {
            factoryRefCount++
            if (isRepeated && cachesRepeatedFactoryAccess) {
              hasRepeatedFactoryAccess = true
            }
          }
          else -> {
            scalarRefCount++
            hasDirectRead = hasDirectRead || directRead
            if (!directRead && graph.tracksScopedReads) {
              hasIndirectRead = true
            }
            if (fromSwitch) {
              hasScalarReadFromSwitch = true
            }
            if (isAccessor) {
              accessorScalarRefCount++
            }
          }
        }
      }
  }

  /**
   * Records a read of a cached request. The first read also counts the canonical provider that the
   * request's initializer reads.
   */
  private fun markCachedRequest(
    contextualTypeKey: IrContextualTypeKey,
    canonicalKey: IrContextualTypeKey = cachedRequests.getValue(contextualTypeKey),
  ) {
    if (!usedCachedRequests.add(contextualTypeKey)) {
      return
    }

    // Child graphs can also read this dependency after graph initialization.
    markAccess(
      canonicalKey,
      consumer = contextualTypeKey,
      isFactory = canonicalKey.requiresProviderInstance,
      isRepeated = graph.hasReservedKey(canonicalKey.typeKey),
      forAdapter = true,
    )
  }
}
