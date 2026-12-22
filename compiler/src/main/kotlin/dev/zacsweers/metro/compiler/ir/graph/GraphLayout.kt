// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.ir.graph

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
  val childCollections: ChildCollectionReads?,
) {
  val propertyCount = shards.sumOf { it.bindings.size }
}

internal class ShardLayout(
  val bindings: List<ShardBinding>,
  val needsGraph: Boolean,
  val initializeInConstructor: Boolean,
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
  val roots = accessors + injectors
  val conversions = providerConversions(roots, bindings)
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
      roots = roots,
      injectorRoots = injectors.toSet(),
      extraKeeps = bindingGraph.keeps().toList() + lifecycleKeys,
      cachedRequests = cachedRequests,
      deferredTypes = sealResult.deferredTypes,
      reachableKeys = sealResult.reachableKeys,
      reuseBinding = { bindings.reusableBinding(it) != null },
      accessorsCanShareCode = !tracing,
    )
  val result = trace("Collect binding properties") { collector.collect() }

  // Factories that accept the canonical provider never read a converted provider.
  val convertedProviderKeys =
    if (metro.options.forceProviderGetters) {
      conversions
    } else {
      conversions intersect result.usedCachedRequests
    }

  val properties = shardBindings(result.initOrder, bindings, convertedProviderKeys)
  val groups = groupByShard(properties)
  val nested = groups.size > 1
  val shards = groups.map { group ->
    val readsGraph = nested && needsGraph(group, bindings, tracing)
    shardLayout(group, collector, readsGraph)
  }

  return GraphLayout(
    shards = shards,
    cachedProviderContextKeys = result.cachedProviderContextKeys,
    childCollections =
      ChildCollectionReads.collect(
        parent = node,
        context = bindings,
        requests = result.chunkedCollections,
        properties = properties,
        children = childValidationResults,
        tracing = tracing,
      ),
  )
}

/** Assign dense IDs after filtering, separately for each generated switch. */
context(metro: IrMetroContext)
private fun ValidationResult.shardLayout(
  bindings: List<ShardBinding>,
  collector: BindingPropertyCollector,
  needsGraph: Boolean,
): ShardLayout {
  val synchronous = mutableListOf<SwitchingBinding>()
  val suspending = mutableListOf<SwitchingBinding>()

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

        val id = dispatch.size
        dispatch += SwitchingBinding(id, binding, property.contextKey)
        property.copy(switchingId = id)
      }
      .asReversed()

  val fieldCount = properties.count { it.propertyKind == PropertyKind.FIELD }
  return ShardLayout(
    bindings = properties,
    needsGraph = needsGraph,
    initializeInConstructor = fieldCount <= metro.options.statementsPerInitFun,
    synchronous = synchronous,
    suspending = suspending,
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
  collected: List<BindingPropertyCollector.CollectedProperty>,
  bindings: BindingPropertyContext,
  conversions: Set<IrContextualTypeKey>,
): List<ShardBinding> {
  val properties = collected.filterNot { (binding, _, requestedKey) ->
    when (binding) {
      // Creator parameters, parent references and bound instances have dedicated storage.
      is IrBinding.Alias,
      is IrBinding.BoundInstance -> true
      is IrBinding.GraphDependency -> binding.token != null || binding.getter == null

      // A parent with Map<K, V> can't supply a child's Map<K, Provider<V>>.
      else -> bindings.reusableBinding(requestedKey) != null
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

  for (key in conversions) {
    val binding = bindingGraph.requireBinding(key)
    val kind =
      if (metro.options.forceProviderGetters) {
        PropertyKind.GETTER
      } else {
        PropertyKind.FIELD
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

  // Keep a key's contextual variants together and count each property against the limit.
  val byKey = properties.groupByTo(mutableMapOf()) { it.typeKey }
  val components = sealResult.componentGroups
  if (components == null) {
    return rebalanceGroups(byKey.values.toList())
  }

  val groups = buildList {
    for (component in components) {
      val members = component.flatMap { byKey.remove(it).orEmpty() }
      if (members.isNotEmpty()) {
        add(members)
      }
    }

    addAll(byKey.values)
  }
  return rebalanceGroups(groups)
}

/** Merge adjacent keys in dependency order without splitting a cycle across shards. */
context(metro: IrMetroContext)
private fun rebalanceGroups(
  groups: List<List<ShardBinding>>,
  targetSize: Int = metro.options.keysPerGraphShard,
): List<List<ShardBinding>> {
  if (groups.size <= 1) {
    return groups
  }

  // Pre-size to worst-case (no merging) to avoid resizing
  val rebalanced = ArrayList<List<ShardBinding>>(groups.size)
  var currentBatch: ArrayList<ShardBinding>? = null
  var pending: List<ShardBinding>? = null

  for (group in groups) {
    val p = pending
    if (p == null) {
      pending = group
      continue
    }

    if (p.size + group.size <= targetSize) {
      // Merge needed.
      // If we don't have a mutable batch yet, create one and copy the pending group into it.
      var batch = currentBatch
      if (batch == null) {
        batch = ArrayList(targetSize)
        batch.addAll(p)
        currentBatch = batch
        pending = batch
      }
      batch.addAll(group)
    } else {
      // Cannot merge, flush the pending group
      rebalanced.add(p)
      pending = group
      currentBatch = null
    }
  }

  if (pending != null) {
    rebalanced.add(pending)
  }

  return rebalanced
}
