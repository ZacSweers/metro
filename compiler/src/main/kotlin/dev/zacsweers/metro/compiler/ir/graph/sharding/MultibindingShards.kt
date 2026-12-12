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
 * counts a whole collection as one key and may omit all its inlined contributions. Keep a separate
 * count for the helper bodies so one large collection can't fill a single class.
 */
internal class MultibindingShards(
  private val context: IrMetroContext,
  private val graphClass: IrClass,
  private val classNames: NameAllocator,
) {
  private val used = MutableObjectIntMap<IrClass>()
  private val available = ArrayDeque<IrClass>()

  /** Shards containing only static helpers have no graph field or initialization step. */
  var additionalShardCount = 0
    private set

  /** Lets helpers that don't fit in their own class go into the graph's property shards. */
  fun registerShards(result: ShardResult) {
    if (!result.isGraphAsShard) {
      for (shard in result.shards) {
        available.addLast(shard.shardClass)
      }
    }
  }

  /** Returns the class that holds a helper with [entryCount] additions for code in [receiver]. */
  fun ownerFor(receiver: IrClass, entryCount: Int): IrClass {
    if (!context.options.enableGraphSharding || reserve(receiver, entryCount)) {
      return receiver
    }

    // Fill existing shards before adding a class for builders whose entries have no properties.
    while (available.isNotEmpty()) {
      val shard = available.first()
      if (reserve(shard, entryCount)) {
        return shard
      }

      available.removeFirst()
    }

    val shard =
      with(context) {
        graphClass.addShardClass(classNames.newName("MultibindingShard").asName()).apply {
          addDefaultConstructor()
        }
      }
    available.addLast(shard)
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
