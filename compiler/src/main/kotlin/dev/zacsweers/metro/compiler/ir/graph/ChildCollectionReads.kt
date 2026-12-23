// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.ir.graph

import dev.zacsweers.metro.compiler.MetroOptions
import dev.zacsweers.metro.compiler.ir.IrContextualTypeKey
import dev.zacsweers.metro.compiler.ir.IrMetroContext
import dev.zacsweers.metro.compiler.ir.IrTypeKey
import dev.zacsweers.metro.compiler.ir.canonicalize
import dev.zacsweers.metro.compiler.ir.graph.sharding.ShardBinding
import dev.zacsweers.metro.compiler.ir.transformers.ValidationResult
import org.jetbrains.kotlin.ir.util.parentClassOrNull

/** Only a relocated extension needs access to the helper's enclosing class. */
internal enum class HelperAccess {
  LOCAL,
  NESTED,
  RELOCATED,
}

/**
 * A child can add entries in the middle of a parent's collection or override an entry's input.
 * Index its ordered entries once so each helper can check its run before we declare the function.
 */
internal class ChildCollectionReads
private constructor(
  private val parent: BindingPropertyContext,
  private val reads: Map<IrContextualTypeKey, List<Read>>,
) {
  private class Read(
    val context: BindingPropertyContext,
    val entries: List<IrTypeKey>,
    val relocated: Boolean,
  ) {
    val indices = entries.withIndex().associate { (index, key) -> key to index }
  }

  fun access(key: IrContextualTypeKey, keys: List<IrTypeKey>): HelperAccess {
    val first = keys.firstOrNull() ?: return HelperAccess.LOCAL
    val candidates = reads[key] ?: return HelperAccess.LOCAL
    var access = HelperAccess.LOCAL

    for (read in candidates) {
      val start = read.indices[first] ?: continue
      if (!read.context.matchesEntries(parent, keys, start, read.entries)) {
        continue
      }

      if (read.relocated) {
        return HelperAccess.RELOCATED
      }

      access = HelperAccess.NESTED
    }

    return access
  }

  companion object {
    context(metro: IrMetroContext)
    fun collect(
      parent: GraphNode.Local,
      context: BindingPropertyContext,
      requests: Set<IrContextualTypeKey>,
      properties: List<ShardBinding>,
      children: List<ValidationResult>,
      tracing: Boolean,
    ): ChildCollectionReads? {
      // Tracing records spans in the graph that requested the collection.
      if (tracing || requests.isEmpty()) {
        return null
      }

      if (children.isEmpty()) {
        return null
      }

      val stored = properties.mapTo(mutableSetOf()) { it.contextKey.canonicalize() }
      val reads = mutableMapOf<IrContextualTypeKey, MutableList<Read>>()
      fun visit(result: ValidationResult, ancestor: BindingPropertyContext) {
        val node = result.node
        val graph = result.bindingGraph
        val child = ancestor.prepareChild(result)
        for (key in requests) {
          if (!graph.requestsCollection(key)) {
            continue
          }

          val binding = graph.findBinding(key.typeKey) as? IrBinding.Multibinding ?: continue
          if (!binding.needsChunks(metro.options)) {
            continue
          }

          // An unchanged collection with a property only needs a read of that property.
          if (key in stored && child.matchesBinding(context, key.typeKey)) {
            continue
          }

          val ordered = binding.orderedEntries()

          val enclosing = generateSequence(node.metroGraphOrFail) { it.parentClassOrNull }
          val relocated = parent.metroGraphOrFail !in enclosing
          reads.getOrPut(key) { mutableListOf() }.add(Read(child, ordered, relocated))
        }

        for (grandchild in result.childValidationResults) {
          visit(grandchild, child)
        }
      }

      for (child in children) {
        visit(child, context)
      }

      if (reads.isEmpty()) {
        return null
      }

      return ChildCollectionReads(context, reads)
    }
  }
}

internal fun IrBinding.Multibinding.needsChunks(options: MetroOptions): Boolean {
  val size = options.multibindingChunkSize
  return size >= 2 && sourceBindings.size > size
}

/** Both buildSet and SetFactory add individual elements before @ElementsIntoSet collections. */
internal fun IrBinding.Multibinding.orderedEntries(): List<IrTypeKey> {
  val entries = dependencies.map { it.typeKey }
  if (!isSet) {
    return entries
  }

  val (collections, elements) =
    entries.partition { it.multibindingKeyData?.isElementsIntoSet == true }
  return elements + collections
}
