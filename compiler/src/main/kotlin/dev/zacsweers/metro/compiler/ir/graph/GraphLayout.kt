// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.ir.graph

import androidx.collection.IntList
import androidx.collection.MutableIntList
import androidx.collection.MutableObjectIntMap
import dev.zacsweers.metro.compiler.MetroOptions
import dev.zacsweers.metro.compiler.asName
import dev.zacsweers.metro.compiler.decapitalizeUS
import dev.zacsweers.metro.compiler.indexingEnabled
import dev.zacsweers.metro.compiler.ir.IrContextualTypeKey
import dev.zacsweers.metro.compiler.ir.IrMetroContext
import dev.zacsweers.metro.compiler.ir.IrTypeKey
import dev.zacsweers.metro.compiler.ir.MemberNamer
import dev.zacsweers.metro.compiler.ir.asCanonicalProviderKey
import dev.zacsweers.metro.compiler.ir.canonicalize
import dev.zacsweers.metro.compiler.ir.graph.SwitchingProviderGenerator.SwitchingBinding
import dev.zacsweers.metro.compiler.ir.graph.sharding.ShardBinding
import dev.zacsweers.metro.compiler.ir.toIrType
import dev.zacsweers.metro.compiler.ir.transformers.ValidationResult
import dev.zacsweers.metro.compiler.ir.wrapInProvider
import dev.zacsweers.metro.compiler.ir.wrapInSuspendProvider
import dev.zacsweers.metro.compiler.suffixIfNot
import dev.zacsweers.metro.compiler.tracing.TraceScope
import dev.zacsweers.metro.compiler.tracing.trace
import org.jetbrains.kotlin.descriptors.ClassKind
import org.jetbrains.kotlin.ir.types.IrType
import org.jetbrains.kotlin.ir.types.defaultType
import org.jetbrains.kotlin.ir.types.typeWith

/**
 * The storage and dispatch decisions for one validated graph, including reads from its children.
 */
internal class GraphLayout(
  val shards: List<ShardLayout>,
  val cachedProviderContextKeys: Set<IrContextualTypeKey>,
  val multibindings: MultibindingLayout,
) {
  val propertyCount = shards.sumOf { it.bindings.size }
}

internal class ShardLayout(
  val bindings: List<ShardBinding>,
  val needsGraph: Boolean,
  val initializeInConstructor: Boolean,
  val synchronous: SwitchingProviderLayout,
  val suspending: SwitchingProviderLayout,
)

/** A shard can share one dispatcher for synchronous bindings and another for suspend bindings. */
internal class SwitchingProviderLayout(
  val bindings: List<SwitchingBinding>,
  /** Null when each binding keeps its own provider. */
  val dispatcherType: IrType?,
  /** A mixed dispatcher can also serve one unscoped provider. */
  val dispatcherBinding: SwitchingBinding?,
  val cacheSize: Int,
) {
  val fieldCount: Int
    get() =
      when {
        dispatcherType == null -> 0
        cacheSize == 0 -> 1
        else -> 2
      }
}

/** The graph reuses scoped values and assisted factory instances. Assisted products stay fresh. */
internal fun IrBinding.requiresMemoizedProvider(): Boolean =
  isScoped() || this is IrBinding.AssistedFactory

/**
 * Group properties and assign switching provider IDs before generating initializers. Validation
 * already recorded what children need from their parent.
 */
context(metro: IrMetroContext, traceScope: TraceScope)
internal fun ValidationResult.layout(
  bindings: BindingPropertyContext,
  tracing: Boolean,
): GraphLayout {
  val accessors = node.accessors.map { it.contextKey }
  val injectors = node.injectors.map { it.contextKey }
  val conversions = providerConversions(accessors + injectors, bindings)
  val cachedRequests =
    if (metro.options.forceProviderGetters) {
      emptyMap()
    } else {
      conversions.associateWith { it.asCanonicalProviderKey(usesSuspendProvider = false) }
    }

  // Lifecycle callbacks can read the same binding as an accessor. Count both reads.
  val lifecycleKeys =
    node.lifecycleCallbacks.flatMap { callback -> callback.parameters.map { it.key } }
  val collector =
    BindingPropertyCollector(
      metroContext = metro,
      graph = bindingGraph,
      sortedKeys = sealResult.sortedKeys,
      accessors = accessors,
      injectorRoots = injectors,
      extraKeeps = bindingGraph.keeps().toList() + lifecycleKeys,
      cachedRequests = cachedRequests,
      deferredTypes = sealResult.deferredTypes,
      reachableKeys = sealResult.reachableKeys,
      reusableBinding = { bindings.reusableBinding(it) },
      tracing = tracing,
    )
  val result = trace("Collect binding properties") { collector.collect() }

  val properties = shardBindings(result, bindings, conversions)
  val groups = groupByShard(properties)
  val eagerProviderInputs = collector.eagerProviderInputs(groups, node.lifecycleCallbacks)
  val nested = groups.size > 1

  val cacheValues = when {
    !bindingGraph.tracksScopedReads -> false
    nested || tracing -> false
    !bindings.isRoot || node.sourceGraph.kind != ClassKind.INTERFACE -> false
    node.metroGraphOrFail.typeParameters.isNotEmpty() -> false
    node.lifecycleCallbacks.isNotEmpty() || node.lifecycleClose != null -> false
    properties.none { it.isScoped } -> false
    else -> metro.metroSymbols.scopedConstructor != null && metro.metroSymbols.jvmVolatile != null
  }

  val shards = groups.map { group ->
    val readsGraph = nested && needsGraph(group, bindings, tracing)
    shardLayout(group, collector, eagerProviderInputs, readsGraph, cacheValues)
  }

  return GraphLayout(
    shards = shards,
    cachedProviderContextKeys = result.cachedProviderContextKeys,
    multibindings =
      multibindingLayout(bindings, collector, result.chunkedCollections, shards, tracing),
  )
}

/** Small direct calls let the JVM inline more constructors in each getter. */
internal fun MetroOptions.directBindingSize(isJvm: Boolean): Int {
  val configured = maxInlineBindingSize
  if (configured != null) {
    return configured
  }

  return if (isJvm) {
    scaledBindingSize(112)
  } else {
    scaledBindingSize(768)
  }
}

/** Every method needs room for at least one binding. */
private fun MetroOptions.scaledBindingSize(units: Int): Int =
  (units * functionChunkingFactor).toInt().coerceAtLeast(1)

/** Assign dense IDs after filtering, separately for each generated switch. */
context(metro: IrMetroContext)
private fun ValidationResult.shardLayout(
  bindings: List<ShardBinding>,
  collector: BindingPropertyCollector,
  eagerProviderInputs: Set<IrTypeKey>,
  needsGraph: Boolean,
  cacheValues: Boolean,
): ShardLayout {
  val properties = bindings.toMutableList()
  val synchronous = MutableIntList(0)
  val suspending = MutableIntList(0)

  // Assign switch IDs in reverse initialization order within each shard.
  for (index in bindings.indices.reversed()) {
    val property = bindings[index]
    if (property.isConvertedProvider) {
      continue
    }

    val binding = property.binding
    val scopedField = cacheValues && property.isScoped
    if (scopedField && binding is IrBinding.ConstructorInjected) {
      if (binding.canBypassFactory() && collector.onlyValueReads(binding.contextualTypeKey)) {
        properties[index] = property.copy(onlyValueReads = true)
        continue
      }
    }

    if (!collector.shouldUseSwitchingProvider(binding, property.propertyKind)) {
      continue
    }

    if (property.contextKey.isWrappedInSuspendProvider) {
      suspending += index
    } else {
      synchronous += index
    }
  }

  fun layout(indices: IntList, isSuspend: Boolean): SwitchingProviderLayout {
    // Count deferred providers too. They get their memoizer in setDelegate().
    val memoizedCount = indices.count { bindings[it].binding.requiresMemoizedProvider() }
    val threshold = metro.options.indexedBindingCacheThreshold
    val dispatch = ArrayList<SwitchingBinding>(indices.size)

    fun assignId(index: Int, kind: CacheSlot.Kind? = null) {
      val id = dispatch.size
      val property = bindings[index]
      properties[index] = property.copy(switchingId = id, cacheSlotKind = kind)
      dispatch += SwitchingBinding(id, property.binding, property.contextKey)
    }

    // Indexed bindings get consecutive IDs from zero. The fields keep their initialization order.
    if (metro.options.indexingEnabled && memoizedCount >= threshold) {
      val values = MutableIntList(0)
      val providers = MutableIntList(0)
      indices.forEach { index ->
        when (collector.cacheSlotKind(bindings[index])) {
          CacheSlot.Kind.VALUE -> values += index
          CacheSlot.Kind.PROVIDER -> providers += index
          null -> Unit
        }
      }

      // Count the groups separately so providers can't push a small value cache over the threshold.
      if (values.size >= threshold) {
        values.forEach { assignId(it, CacheSlot.Kind.VALUE) }
      }

      // A provider-only array saves no allocations if the graph fills every slot at startup.
      if (providers.size >= threshold) {
        val hasValueSlots = dispatch.isNotEmpty()
        if (hasValueSlots || providers.any { bindings[it].typeKey !in eagerProviderInputs }) {
          providers.forEach { assignId(it, CacheSlot.Kind.PROVIDER) }
        }
      }
    }

    val cacheSize = dispatch.size
    indices.forEach { index ->
      if (properties[index].switchingId == null) {
        assignId(index)
      }
    }

    // A memoized binding can share its dispatcher with any other provider.
    // Even a lone assisted factory uses the dispatcher to build its implementation on first use.
    val hasPeer = memoizedCount > 0 && dispatch.size > 1
    val needsDispatcher =
      hasPeer || dispatch.any { it.binding is IrBinding.AssistedFactory }
    val canShare = metro.options.enableSwitchingProviders && needsDispatcher
    val dispatcherType =
      when {
        cacheSize == 0 && !canShare -> null
        isSuspend -> metro.metroSymbols.metroSuspendSwitchingProvider.defaultType
        else -> metro.metroSymbols.metroSwitchingProvider.defaultType
      }

    // The first unscoped provider needs its final ID after the indexed groups.
    val dispatcherBinding =
      if (canShare) {
        dispatch.firstOrNull { !it.binding.requiresMemoizedProvider() }
      } else {
        null
      }

    return SwitchingProviderLayout(dispatch, dispatcherType, dispatcherBinding, cacheSize)
  }

  val syncLayout = layout(synchronous, isSuspend = false)
  val suspendLayout = layout(suspending, isSuspend = true)
  val bindingFields = properties.count {
    it.propertyKind == PropertyKind.FIELD && it.cacheSlotKind == null
  }
  val fieldCount = bindingFields + syncLayout.fieldCount + suspendLayout.fieldCount

  return ShardLayout(
    bindings = properties,
    needsGraph = needsGraph,
    initializeInConstructor = fieldCount <= metro.options.statementsPerInitFun,
    synchronous = syncLayout,
    suspending = suspendLayout,
  )
}

context(metro: IrMetroContext)
private fun ValidationResult.needsGraph(
  properties: List<ShardBinding>,
  bindings: BindingPropertyContext,
  tracing: Boolean,
): Boolean {
  if (tracing) {
    return true
  }

  val local = properties.mapTo(mutableSetOf()) { it.contextKey.canonicalize() }
  return properties.any { property ->
    // A provider adapter can read a graph input or an ancestor's provider even when the
    // binding itself has no dependencies.
    if (property.isConvertedProvider) {
      val readsInput = property.binding is IrBinding.BoundInstance
      if (readsInput || bindings.reusableBinding(property.contextKey) != null) {
        return@any true
      }
    }

    // A scalar and its provider share storage. Maps of providers keep their own entries.
    property.binding.dependencies.any { dependency ->
      dependency.typeKey == node.typeKey || dependency.canonicalize() !in local
    }
  }
}

/** Includes graph inputs and inherited providers that need a local adapter. */
context(metro: IrMetroContext)
private fun ValidationResult.providerConversions(
  roots: List<IrContextualTypeKey>,
  bindings: BindingPropertyContext,
): Set<IrContextualTypeKey> = buildSet {
  fun collect(requests: List<IrContextualTypeKey>) {
    for (key in requests) {
      if (!metro.metroSymbols.providerTypeConverter.needsCachedConversion(key)) {
        continue
      }

      val binding = bindingGraph.findBinding(key.typeKey) ?: continue
      if (binding is IrBinding.Absent) {
        continue
      }

      if (binding is IrBinding.GraphDependency && binding.canPassThrough(key)) {
        continue
      }

      add(key)
    }
  }

  collect(roots)
  for (key in sealResult.sortedKeys) {
    if (key !in sealResult.reachableKeys) {
      continue
    }

    val binding = bindingGraph.requireBinding(key)
    if (bindings.reusableBinding(binding.contextualTypeKey) == null) {
      collect(binding.dependencies)
    }
  }
}

/** Keep a binding's provider and any adapters together in dependency order. */
context(metro: IrMetroContext)
private fun ValidationResult.shardBindings(
  result: BindingPropertyCollector.Result,
  bindings: BindingPropertyContext,
  conversions: Set<IrContextualTypeKey>,
): List<ShardBinding> {
  val properties =
    result.initOrder.filterNot { (binding, kind = propertyKind, requestedKey = contextualTypeKey) ->
      when (binding) {
        // Creator parameters, parent references and bound instances have dedicated storage.
        is IrBinding.BoundInstance -> true
        is IrBinding.GraphDependency -> binding.token != null || binding.getter == null

        // Depth limiting can add a getter after collection. A parent getter can serve that read.
        else -> kind == PropertyKind.GETTER && bindings.reusableBinding(requestedKey) != null
      }
    }

  val byKey = mutableMapOf<IrTypeKey, MutableList<ShardBinding>>()
  for (property in properties) {
    byKey.getOrPut(property.initOrderKey) { mutableListOf() }.add(shardBinding(property))
  }

  // Factories that accept the canonical provider never read a converted provider.
  val cached = result.usedCachedRequests
  val adapters =
    if (metro.options.forceProviderGetters) {
      conversions + cached
    } else {
      cached
    }
  for (key in adapters) {
    val binding = bindingGraph.requireBinding(key)
    val kind =
      if (key in cached) {
        PropertyKind.FIELD
      } else {
        PropertyKind.GETTER
      }
    val adapter =
      ShardBinding(
        binding = binding,
        typeKey = key.typeKey,
        contextKey = key,
        propertyKind = kind,
        irType = key.toIrType(),
        nameHint = "${binding.nameHint.decapitalizeUS()}ConvertedProvider".asName(),
        kind = MemberNamer.Kind.PROVIDER,
        isScoped = false,
        isConvertedProvider = true,
      )
    byKey.getOrPut(key.typeKey) { mutableListOf() }.add(adapter)
  }

  return buildList {
    for (key in sealResult.sortedKeys) {
      addAll(byKey.remove(key).orEmpty())
    }
    for (remaining in byKey.values) {
      addAll(remaining)
    }
  }
}

context(metro: IrMetroContext)
private fun ValidationResult.shardBinding(
  property: BindingPropertyCollector.CollectedProperty,
): ShardBinding {
  val (
    binding, propertyType = propertyKind, collectedContextKey = contextualTypeKey, isProviderType) =
    property
  val key = binding.typeKey
  val isSuspendBinding = bindingGraph.isSuspend(binding, collectedContextKey)

  val isProviderField = propertyType == PropertyKind.FIELD && isProviderType
  val isProviderGetter = propertyType == PropertyKind.GETTER && isProviderType
  val requiresProviderWrapper = propertyType == PropertyKind.FIELD || isProviderGetter

  // A getter returns a suspend provider so its caller can invoke it in a suspend context.
  val usesSuspendProvider = isSuspendBinding && requiresProviderWrapper
  val finalContextKey =
    when {
      // Provider fields keep the declared map values even when the lookup key strips their wrappers.
      isProviderField && binding !is IrBinding.Multibinding ->
        collectedContextKey.asCanonicalProviderKey(usesSuspendProvider)
      usesSuspendProvider -> collectedContextKey.wrapInSuspendProvider()
      isProviderType -> collectedContextKey.wrapInProvider()
      else -> collectedContextKey
    }

  val suffix: String
  val kind: MemberNamer.Kind
  val irType =
    if (binding is IrBinding.ConstructorInjected && binding.isAssisted) {
      suffix = "Factory"
      kind = MemberNamer.Kind.FACTORY
      binding.classFactory.factoryClass.typeWith()
    } else {
      if (isProviderType) {
        suffix =
          if (usesSuspendProvider) {
            "SuspendProvider"
          } else {
            "Provider"
          }
        kind = MemberNamer.Kind.PROVIDER
      } else {
        suffix = ""
        kind = MemberNamer.Kind.INSTANCE
      }
      finalContextKey.toIrType()
    }

  return ShardBinding(
    binding = binding,
    typeKey = key,
    isDeferred = key in sealResult.deferredTypes,
    propertyKind = propertyType,
    contextKey = finalContextKey,
    irType = irType,
    nameHint = binding.nameHint.decapitalizeUS().suffixIfNot(suffix).asName(),
    kind = kind,
    isScoped = binding.isScoped(),
  )
}

context(metro: IrMetroContext)
private fun ValidationResult.groupByShard(bindings: List<ShardBinding>): List<List<ShardBinding>> {
  val options = metro.options
  if (bindings.isEmpty()) {
    return emptyList()
  }

  if (!options.enableGraphSharding || bindings.size <= options.keysPerGraphShard) {
    return listOf(bindings)
  }

  // Nested shards construct assisted targets inline to avoid reading an uninitialized field.
  // Exclude them before sizing the shards so an assisted target can't leave an empty shard.
  val properties = bindings.filterNot {
    it.binding is IrBinding.ConstructorInjected && it.binding.isAssisted
  }

  val limit = options.keysPerGraphShard
  val components = sealResult.componentGroups

  // A provider and its adapters must stay in the same shard.
  val byKey = properties.groupByTo(mutableMapOf()) { it.typeKey }

  if (components == null && byKey.size == properties.size) {
    return properties.chunked(limit)
  }

  val shards = mutableListOf<MutableList<ShardBinding>>()
  val available = ArrayDeque<Int>()
  val shardByKey = MutableObjectIntMap<IrTypeKey>()

  // Carry the latest dependency through aliases and inlined bindings with no property of their own.
  fun earliestShard(key: IrTypeKey): Int {
    val binding = bindingGraph.findBinding(key) ?: return 0

    var earliest = 0
    for (dependency in binding.dependencies) {
      earliest = maxOf(earliest, shardByKey.getOrDefault(dependency.typeKey, 0))
    }

    return earliest
  }

  fun place(group: List<ShardBinding>, earliest: Int): Int {
    if (group.isEmpty()) {
      return earliest
    }

    // Checking only the most recent open shard keeps placement linear.
    val index = available.lastOrNull()
    if (index != null && index >= earliest) {
      val shard = shards[index]
      if (shard.size + group.size <= limit) {
        shard.addAll(group)
        if (shard.size == limit) {
          available.removeLast()
        }

        return index
      }
    }

    shards.add(group.toMutableList())
    if (group.size < limit) {
      available.addLast(shards.lastIndex)
    }

    return shards.lastIndex
  }

  if (components == null) {
    for (key in sealResult.sortedKeys) {
      shardByKey[key] = place(byKey.remove(key).orEmpty(), earliestShard(key))
    }
  } else {
    // Keep a whole cycle together, including the keys that have no property.
    for (component in components) {
      val members = component.flatMap { byKey.remove(it).orEmpty() }
      val index = place(members, component.maxOf(::earliestShard))
      for (key in component) {
        shardByKey[key] = index
      }
    }
  }

  // Keep properties outside the sorted graph at the end.
  for (group in byKey.values) {
    place(group, shards.lastIndex)
  }

  return shards
}
