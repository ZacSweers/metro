// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.ir.graph.sharding

import androidx.collection.MutableObjectIntMap
import dev.zacsweers.metro.compiler.NameAllocator
import dev.zacsweers.metro.compiler.asName
import dev.zacsweers.metro.compiler.ir.IrMetroContext
import dev.zacsweers.metro.compiler.ir.addDefaultConstructor
import org.jetbrains.kotlin.ir.declarations.IrClass

/**
 * Places multibinding helpers by the number of additions they generate. The property shard planner
 * counts a whole collection as one key and may omit all its inlined entries. Each helper uses the
 * space left after counting the shard's properties and earlier helpers.
 */
internal class MultibindingShards(
  private val context: IrMetroContext,
  private val graphClass: IrClass,
  private val classNames: NameAllocator,
) {
  private val used = MutableObjectIntMap<IrClass>()
  private val available = mutableListOf<IrClass>()

  /** Shards containing only static helpers have no graph field or initialization step. */
  var additionalShardCount = 0
    private set

  /** Lets helpers that don't fit in their own class go into the graph's property shards. */
  fun registerShards(result: ShardResult) {
    for (shard in result.shards) {
      used[shard.shardClass] = shard.properties.size

      val hasRoom = shard.properties.size < context.options.keysPerGraphShard
      if (!result.isGraphAsShard && hasRoom) {
        available.add(shard.shardClass)
      }
    }
  }

  /** Returns the class that holds a helper with [entryCount] additions for code in [receiver]. */
  fun ownerFor(receiver: IrClass, entryCount: Int): IrClass {
    if (!context.options.enableGraphSharding || reserve(receiver, entryCount)) {
      return receiver
    }

    // A smaller helper can still fit in a shard that has too little space for this one.
    val candidates = available.iterator()

    while (candidates.hasNext()) {
      val shard = candidates.next()
      val fits = reserve(shard, entryCount)
      if (used[shard] >= context.options.keysPerGraphShard) {
        candidates.remove()
      }

      if (fits) {
        return shard
      }
    }

    val shard =
      with(context) {
        graphClass.addShardClass(classNames.newName("MultibindingShard").asName()).apply {
          addDefaultConstructor()
        }
      }

    if (entryCount < context.options.keysPerGraphShard) {
      available.add(shard)
    }

    additionalShardCount++
    used[shard] = entryCount

    return shard
  }

  private fun reserve(owner: IrClass, entryCount: Int): Boolean {
    val total = used.getOrDefault(owner, 0) + entryCount
    if (total > context.options.keysPerGraphShard) {
      return false
    }

    used[owner] = total
    return true
  }
}
