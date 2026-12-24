// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.ir.graph

import androidx.collection.MutableObjectIntMap
import dev.zacsweers.metro.compiler.MetroOptions
import dev.zacsweers.metro.compiler.asName
import dev.zacsweers.metro.compiler.decapitalizeUS
import dev.zacsweers.metro.compiler.ir.IrContextualTypeKey
import dev.zacsweers.metro.compiler.ir.IrMetroContext
import dev.zacsweers.metro.compiler.ir.IrTypeKey
import dev.zacsweers.metro.compiler.ir.MemberNamer
import dev.zacsweers.metro.compiler.ir.asCanonicalProviderKey
import dev.zacsweers.metro.compiler.ir.canonicalize
import dev.zacsweers.metro.compiler.ir.graph.SwitchingProviderGenerator.SwitchingBinding
import dev.zacsweers.metro.compiler.ir.graph.sharding.ShardBinding
import dev.zacsweers.metro.compiler.ir.metroGraphOrFail
import dev.zacsweers.metro.compiler.ir.toIrType
import dev.zacsweers.metro.compiler.ir.transformers.ValidationResult
import dev.zacsweers.metro.compiler.ir.wrapInProvider
import dev.zacsweers.metro.compiler.ir.wrapInSuspendProvider
import dev.zacsweers.metro.compiler.ir.writeDiagnostic
import dev.zacsweers.metro.compiler.letIf
import dev.zacsweers.metro.compiler.suffixIfNot
import dev.zacsweers.metro.compiler.tracing.TraceScope
import dev.zacsweers.metro.compiler.tracing.diagnosticTag
import dev.zacsweers.metro.compiler.tracing.trace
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
  val fieldChunks: BindingChunks,
  val delegateChunks: BindingChunks,
  val synchronous: List<SwitchingBinding>,
  val suspending: List<SwitchingBinding>,
)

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
      accessorsCanShareCode = !tracing,
    )
  val result = trace("Collect binding properties") { collector.collect() }

  val properties = shardBindings(result, bindings, conversions)
  val groups = groupByShard(properties)
  val nested = groups.size > 1
  val shards = groups.map { group ->
    val readsGraph = nested && needsGraph(group, bindings, tracing)
    shardLayout(group, collector, readsGraph)
  }

  return GraphLayout(
    shards = shards,
    cachedProviderContextKeys = result.cachedProviderContextKeys,
    multibindings =
      multibindingLayout(bindings, collector, result.chunkedCollections, shards, tracing),
  )
}

/**
 * Keep the configured statement limit and end a group early if the next expression won't fit. Only
 * that group shrinks. A single large expression can use a whole method.
 */
internal class BindingChunks(options: MetroOptions) {
  private val statementLimit = options.bindingChunkSize
  private val sizeLimit = options.maxInlineBindingSize
  private var used = 0
  private var count = 0
  private val boundaries = mutableListOf<Int>()

  val fitsInConstructor: Boolean
    get() = boundaries.isEmpty()

  /** Leave unused IDs at the end of a short group so division still selects the right helper. */
  fun add(size: Int): Int {
    var slot = count - (boundaries.lastOrNull() ?: 0)
    val tooWide = slot > 0 && size > sizeLimit - used

    if (slot == statementLimit || tooWide) {
      boundaries += count
      slot = 0
      used = 0
    }

    count++
    used += size

    return boundaries.size * statementLimit + slot
  }

  /** Apply the same boundaries to the initializer statements in layout order. */
  fun <T> forEachChunk(items: List<T>, action: (List<T>) -> Unit) {
    check(items.size == count)
    var start = 0

    for (end in boundaries) {
      action(items.subList(start, end))
      start = end
    }

    action(items.subList(start, count))
  }
}

/** Each generated provider owns an independent series of dense switches. */
private class SwitchLayout(options: MetroOptions) {
  val bindings = mutableListOf<SwitchingBinding>()
  private val chunks = BindingChunks(options)

  fun add(property: ShardBinding): Int {
    val id = chunks.add(property.expressionSize)
    bindings += SwitchingBinding(id, property.binding, property.contextKey)
    return id
  }
}

/** Assign IDs after filtering, separately for each generated switch. */
context(metro: IrMetroContext)
private fun ValidationResult.shardLayout(
  bindings: List<ShardBinding>,
  collector: BindingPropertyCollector,
  needsGraph: Boolean,
): ShardLayout {
  val synchronous = SwitchLayout(metro.options)
  val suspending = SwitchLayout(metro.options)

  // Assign switch IDs in reverse initialization order within each shard.
  val properties =
    bindings
      .asReversed()
      .map { property ->
        if (property.isConvertedProvider) {
          return@map property
        }

        val binding = property.binding
        if (!collector.shouldUseSwitchingProvider(binding, property.propertyKind)) {
          return@map property
        }

        val dispatch =
          if (bindingGraph.isSuspend(binding, property.contextKey)) {
            suspending
          } else {
            synchronous
          }

        property.copy(switchingId = dispatch.add(property))
      }
      .asReversed()

  val fieldChunks = BindingChunks(metro.options)
  val delegateChunks = BindingChunks(metro.options)

  for (property in properties) {
    if (property.propertyKind != PropertyKind.FIELD) {
      continue
    }

    // Only the switch body constructs the value. Its field stores the provider.
    val size =
      if (property.switchingId == null) {
        property.expressionSize
      } else {
        1
      }
    if (property.isDeferred) {
      // The field holds a placeholder until the graph installs its delegate.
      fieldChunks.add(1)
      delegateChunks.add(size)
    } else {
      fieldChunks.add(size)
    }
  }

  return ShardLayout(
    bindings = properties,
    needsGraph = needsGraph,
    fieldChunks = fieldChunks,
    delegateChunks = delegateChunks,
    synchronous = synchronous.bindings,
    suspending = suspending.bindings,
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
    result.initOrder.filterNot { (binding, kind, requestedKey) ->
      when (binding) {
        // Creator parameters, parent references and bound instances have dedicated storage.
        is IrBinding.BoundInstance -> true
        is IrBinding.GraphDependency -> binding.token != null || binding.getter == null

        // Depth limiting can add a getter after collection. A parent getter can serve that read.
        else -> kind == PropertyKind.GETTER && bindings.reusableBinding(requestedKey) != null
      }
    }

  val tag = node.metroGraphOrFail.diagnosticTag
  writeDiagnostic("keys-providerProperties", "$tag.txt") {
    properties.joinToString("\n") { it.binding.typeKey.toString() }
  }
  writeDiagnostic("keys-scopedProviderProperties", "$tag.txt") {
    properties.filter { it.binding.isScoped() }.joinToString("\n") { it.binding.typeKey.toString() }
  }

  val byKey = mutableMapOf<IrTypeKey, MutableList<ShardBinding>>()
  for (property in properties) {
    val key = property.binding.typeKey
    byKey.getOrPut(key) { mutableListOf() }.add(shardBinding(property))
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
  val (binding, propertyType, collectedContextKey, isProviderType) = property
  val key = binding.typeKey
  val isSuspendBinding = bindingGraph.isSuspend(binding, collectedContextKey)

  val isProviderGetter = propertyType == PropertyKind.GETTER && isProviderType
  val requiresProviderWrapper = propertyType == PropertyKind.FIELD || isProviderGetter

  // A getter returns a suspend provider so its caller can invoke it in a suspend context.
  val usesSuspendProvider = isSuspendBinding && requiresProviderWrapper
  val finalContextKey =
    if (usesSuspendProvider) {
      collectedContextKey.wrapInSuspendProvider()
    } else {
      collectedContextKey.letIf(isProviderType) { it.wrapInProvider() }
    }
  val suffix: String
  val kind: MemberNamer.Kind
  val irType =
    if (binding is IrBinding.ConstructorInjected && binding.isAssisted) {
      suffix = "Factory"
      kind = MemberNamer.Kind.FACTORY
      binding.classFactory.factoryClass.typeWith()
    } else if (propertyType == PropertyKind.GETTER || binding is IrBinding.Multibinding) {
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
    } else if (isSuspendBinding) {
      // Suspend bindings use SuspendProvider<T> for field storage
      suffix = "SuspendProvider"
      kind = MemberNamer.Kind.PROVIDER
      metro.metroSymbols.metroSuspendProvider.typeWith(key.type)
    } else {
      suffix = "Provider"
      kind = MemberNamer.Kind.PROVIDER
      metro.metroSymbols.metroProvider.typeWith(key.type)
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
    expressionSize = property.expressionSize,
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
