// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.ir.graph

import dev.zacsweers.metro.compiler.ir.IrContextualTypeKey
import dev.zacsweers.metro.compiler.ir.IrMetroContext
import dev.zacsweers.metro.compiler.ir.IrTypeKey
import dev.zacsweers.metro.compiler.ir.canonicalize
import dev.zacsweers.metro.compiler.ir.graph.sharding.MultibindingShards
import dev.zacsweers.metro.compiler.ir.graph.sharding.ShardBinding
import dev.zacsweers.metro.compiler.ir.irLazy
import dev.zacsweers.metro.compiler.ir.transformers.ValidationResult
import dev.zacsweers.metro.compiler.ir.wrapInProvider
import org.jetbrains.kotlin.descriptors.DescriptorVisibilities

/** The collection builders in a graph and the shards needed for their helpers. */
internal class MultibindingLayout(
  val collections: Map<IrContextualTypeKey, Helpers>,
  val additionalShardCount: Int,
  val exposedShards: Set<Int>,
) {
  /**
   * A direct set saves its @ElementsIntoSet results before adding individual elements. Other
   * collection builders use a single sequence of [entries].
   */
  class Helpers(
    val entries: List<Chunk>,
    val batches: List<Chunk> = emptyList(),
  )

  sealed interface Chunk {
    class Inherited(val helper: BindingPropertyContext.MultibindingChunk) : Chunk

    /** [staticOwner] is null for a method on the class that builds the collection. */
    class Local(
      val start: Int,
      val end: Int,
      val staticOwner: Int?,
      val sharedKey: IrContextualTypeKey?,
    ) : Chunk {
      val isStatic = staticOwner != null
      val visibility =
        if (isStatic || sharedKey != null) {
          DescriptorVisibilities.INTERNAL
        } else {
          DescriptorVisibilities.PRIVATE
        }
    }
  }

  companion object {
    val EMPTY = MultibindingLayout(emptyMap(), 0, emptySet())
  }
}

/** Assign helper ranges and owners before creating any shard or switching provider classes. */
context(metro: IrMetroContext)
internal fun ValidationResult.multibindingLayout(
  bindings: BindingPropertyContext,
  collector: BindingPropertyCollector,
  requests: Set<IrContextualTypeKey>,
  shards: List<ShardLayout>,
  tracing: Boolean,
): MultibindingLayout {
  if (requests.isEmpty()) {
    return MultibindingLayout.EMPTY
  }

  val options = metro.options
  val placement = MultibindingShards(options, shards)
  val properties = mutableMapOf<IrContextualTypeKey, ShardBinding>()
  val owners = mutableMapOf<IrContextualTypeKey, Int>()

  for ((index, shard = value) in shards.withIndex()) {
    for (property in shard.bindings) {
      // The adapter can construct the canonical provider in its own initializer.
      val key =
        if (property.isConvertedProvider) {
          property.contextKey
        } else {
          property.contextKey.canonicalize()
        }

      properties[key] = property
      if (shards.size > 1) {
        owners[property.contextKey] = index
      }
    }
  }

  // Collect child reads only when a helper can be shared.
  val children by irLazy {
    ChildCollectionReads.collect(
      parent = node,
      context = bindings,
      requests = requests,
      properties = properties.keys,
      children = childValidationResults,
      tracing = tracing,
    )
  }

  // Reserve property helpers first, then accessor helpers in declaration order.
  val ordered = mutableSetOf<IrContextualTypeKey>()
  properties.keys.filterTo(ordered) { it in requests }

  for (accessor in node.accessors) {
    val key = accessor.contextKey.canonicalize()
    if (key in requests) {
      ordered += key
    }
  }

  ordered.addAll(requests)

  // A traced collection must record spans against the requesting graph.
  val hasAncestor = node.parentGraph != null && !tracing
  val collections = ordered.associateWith { key ->
    val binding = bindingGraph.requireBinding(key) as IrBinding.Multibinding
    val use = collector.collectionUse(key, properties)
    val shard = owners[use.property?.contextKey]
    val receiver = placement.receiver(shard, use.property)
    val usesFactory = tracing || use.usesFactory
    val collection =
      if (usesFactory) {
        key.wrapInProvider()
      } else {
        key
      }

    // A self-contained shard has no path to an ancestor graph.
    val hasGraph = shard == null || shards[shard].needsGraph
    val parent = bindings.takeIf { hasAncestor && hasGraph }

    // A generic graph can share helpers only through a shard.
    val genericReceiver = shard == null && node.metroGraphOrFail.typeParameters.isNotEmpty()
    val childReads =
      if (genericReceiver || use.property?.switchingId != null) {
        null
      } else {
        children
      }

    fun chunks(entries: List<IrTypeKey>) =
      placement.chunks(receiver, collection, entries, parent, childReads)

    val entries = binding.orderedEntries()
    if (binding.isSet && !usesFactory) {
      val count = entries.count { it.multibindingKeyData?.isElementsIntoSet == true }
      val split = entries.size - count
      val batches =
        if (count > options.multibindingChunkSize) {
          chunks(entries.subList(split, entries.size))
        } else {
          emptyList()
        }

      MultibindingLayout.Helpers(chunks(entries.subList(0, split)), batches)
    } else {
      MultibindingLayout.Helpers(chunks(entries))
    }
  }

  return MultibindingLayout(collections, placement.additionalShardCount, placement.exposedShards)
}
