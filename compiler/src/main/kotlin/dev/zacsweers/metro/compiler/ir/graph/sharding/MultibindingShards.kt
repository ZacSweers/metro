// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.ir.graph.sharding

import dev.zacsweers.metro.compiler.MetroOptions
import dev.zacsweers.metro.compiler.ir.IrContextualTypeKey
import dev.zacsweers.metro.compiler.ir.IrMetroContext
import dev.zacsweers.metro.compiler.ir.IrTypeKey
import dev.zacsweers.metro.compiler.ir.canonicalize
import dev.zacsweers.metro.compiler.ir.graph.BindingPropertyContext
import dev.zacsweers.metro.compiler.ir.graph.ChildCollectionReads
import dev.zacsweers.metro.compiler.ir.graph.HelperAccess
import dev.zacsweers.metro.compiler.ir.graph.MultibindingLayout.Chunk
import dev.zacsweers.metro.compiler.ir.graph.ShardLayout

/**
 * A collection can have one property and hundreds of inlined entries. Count a helper's additions
 * against the space left after the class's properties and earlier helpers. Calls to an ancestor's
 * helper use no local space.
 */
internal class MultibindingShards(
  private val options: MetroOptions,
  private val layouts: List<ShardLayout>,
) {
  /** A graph method, shard or switching provider can have its own instance helpers. */
  class Owner(val index: Int?, var used: Int = 0)

  // A helper must fit in one shard even when the configured chunk size is larger.
  private val chunkSize =
    if (options.enableGraphSharding) {
      minOf(options.multibindingChunkSize, options.keysPerGraphShard)
    } else {
      options.multibindingChunkSize
    }

  private val graph = Owner(null, layouts.singleOrNull()?.bindings?.size ?: 0)
  private val propertyShards = layouts.mapIndexed { index, shard ->
    Owner(index, shard.bindings.size)
  }
  private val switches = mutableMapOf<Pair<Int?, Boolean>, Owner>()
  private val available = mutableListOf<Owner>()

  /** Shards containing only static helpers have no graph field or initialization step. */
  var additionalShardCount = 0
    private set

  val exposedShards = mutableSetOf<Int>()

  init {
    if (layouts.size > 1) {
      propertyShards.filterTo(available) { it.used < options.keysPerGraphShard }
    }
  }

  /** A switching provider has a separate budget from the graph or shard that encloses it. */
  fun receiver(shard: Int?, property: ShardBinding?): Owner {
    if (property?.switchingId != null) {
      return switches.getOrPut(shard to property.contextKey.isWrappedInSuspendProvider) {
        Owner(null)
      }
    }

    return if (shard == null) {
      graph
    } else {
      propertyShards[shard]
    }
  }

  /** Reuse matching runs of entries. Only local additions need space on this graph. */
  context(metro: IrMetroContext)
  fun chunks(
    receiver: Owner,
    collection: IrContextualTypeKey,
    entries: List<IrTypeKey>,
    parent: BindingPropertyContext?,
    children: ChildCollectionReads?,
  ): List<Chunk> = buildList {
    val key = collection.canonicalize()
    var start = 0

    fun local(until: Int) {
      while (start < until) {
        val end = minOf(until, start + chunkSize)
        val access = children?.access(key, entries.subList(start, end)) ?: HelperAccess.LOCAL
        val owner = ownerFor(receiver, end - start)
        if (access == HelperAccess.RELOCATED) {
          // A relocated extension must see both the helper's class and its receiver type.
          owner.index?.let(exposedShards::add)
          receiver.index?.let(exposedShards::add)
        }

        val sharedKey = collection.takeUnless { access == HelperAccess.LOCAL }
        val staticOwner = owner.index.takeUnless { owner === receiver }
        add(Chunk.Local(start, end, staticOwner, sharedKey))
        start = end
      }
    }

    if (parent != null) {
      var index = 0
      while (index < entries.size) {
        val inherited = parent.reusableChunk(collection, entries, index)
        if (inherited == null) {
          index++
          continue
        }

        local(index)
        add(Chunk.Inherited(inherited))
        index += inherited.keys.size
        start = index
      }
    }

    local(entries.size)
  }

  private fun ownerFor(receiver: Owner, entryCount: Int): Owner {
    if (!options.enableGraphSharding || receiver.reserve(entryCount)) {
      return receiver
    }

    // A smaller helper can still fit in a shard that has too little space for this one.
    val candidates = available.iterator()
    while (candidates.hasNext()) {
      val shard = candidates.next()
      val fits = shard.reserve(entryCount)
      if (shard.used >= options.keysPerGraphShard) {
        candidates.remove()
      }

      if (fits) {
        return shard
      }
    }

    val shard = Owner(layouts.size + additionalShardCount, entryCount)
    if (entryCount < options.keysPerGraphShard) {
      available.add(shard)
    }

    additionalShardCount++
    return shard
  }

  private fun Owner.reserve(entryCount: Int): Boolean {
    if (used + entryCount > options.keysPerGraphShard) {
      return false
    }

    used += entryCount
    return true
  }
}
