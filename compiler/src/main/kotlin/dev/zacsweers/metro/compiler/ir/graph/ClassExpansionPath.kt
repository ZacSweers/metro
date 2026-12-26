// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.ir.graph

import dev.zacsweers.metro.compiler.MetroIds
import dev.zacsweers.metro.compiler.graph.computeStronglyConnectedComponents
import dev.zacsweers.metro.compiler.ir.IrTypeKey
import dev.zacsweers.metro.compiler.ir.collectTypeParameters
import dev.zacsweers.metro.compiler.ir.deepRemapperFor
import dev.zacsweers.metro.compiler.ir.irLazy
import dev.zacsweers.metro.compiler.ir.rawType
import dev.zacsweers.metro.compiler.ir.rawTypeOrNull
import java.util.SortedSet
import org.jetbrains.kotlin.ir.symbols.IrTypeParameterSymbol
import org.jetbrains.kotlin.ir.types.IrSimpleType
import org.jetbrains.kotlin.ir.types.IrType
import org.jetbrains.kotlin.ir.types.typeOrNull
import org.jetbrains.kotlin.ir.types.typeWith
import org.jetbrains.kotlin.ir.util.classId
import org.jetbrains.kotlin.ir.util.defaultType
import org.jetbrains.kotlin.ir.util.isNullable

/** Match the IDE's headroom for repeated class substitutions. */
internal const val EXTRA_TYPE_NODES = 256
private const val EXTRA_TYPE_DEPTH = 32

/** A type can double in size while a fixed argument hides its change in depth. */
internal class ClassTypeSize(val nodes: Int, val depth: Int)

/** Stop at the size limit before flattening a shared type into an entire tree. Stars are leaves. */
internal fun IrType.classTypeSize(limit: Int = Int.MAX_VALUE): ClassTypeSize {
  var nodes = 0
  var depth = 0

  fun visit(type: IrType?, level: Int) {
    nodes++
    depth = maxOf(level, depth)
    if (type is IrSimpleType) {
      for (argument in type.arguments) {
        if (nodes > limit) {
          return
        }

        visit(argument.typeOrNull, level + 1)
      }
    }
  }

  visit(this, 1)
  return ClassTypeSize(nodes, depth)
}

/** An injector takes its arguments from the target class inside MembersInjector<T>. */
private fun IrTypeKey.subject(): IrSimpleType? {
  val simple = type as? IrSimpleType ?: return null
  if (classId == MetroIds.ClassIds.MembersInjector) {
    return simple.arguments.singleOrNull()?.typeOrNull as? IrSimpleType
  }

  return simple
}

/** The template keeps the qualifier and distinguishes a constructor from its member injector. */
internal fun IrTypeKey.classRequest(): ClassRequest? {
  val subject = subject() ?: return null
  val owner = subject.rawTypeOrNull() ?: return null
  if (owner.classId == null) {
    return null
  }

  val template =
    if (classId == MetroIds.ClassIds.MembersInjector) {
      type.rawType().typeWith(owner.defaultType)
    } else {
      owner.defaultType
    }

  return ClassRequest(this, subject, copy(type = template, originalType = template))
}

/** A concrete request and the declaration used to resolve all its specializations. */
internal class ClassRequest(val key: IrTypeKey, val type: IrSimpleType, val template: IrTypeKey) {
  private val remapper by irLazy { type.rawType().deepRemapperFor(type) }

  /** Both inputs are canonical. Remap just the key so repeated arguments share a subtree. */
  fun substitute(dependency: IrTypeKey): IrTypeKey =
    dependency.copy(type = remapper.remapType(dependency.type))
}

/**
 * Walk class dependencies depth first. A breadth-first search can exhaust the heap on siblings
 * before any one path gets deep. Keep the first request for each declaration on the active path.
 */
internal class ClassExpansionPath(private val declared: ClassTypeSize) {
  private val frames = ArrayDeque<Frame>()
  private val first = mutableMapOf<IrTypeKey, Frame>()
  val visited: Set<IrTypeKey>
    field: MutableSet<IrTypeKey> = mutableSetOf()

  /** The last dependency read is the written edge to the next frame. */
  private class Frame(val request: ClassRequest, val binding: IrBinding) {
    val dependencies = binding.dependencies.listIterator()
    val current: IrTypeKey
      get() = binding.dependencies[dependencies.previousIndex()].typeKey
  }

  /** Only successfully resolved declarations contribute a path or a completed key. */
  fun push(request: ClassRequest, binding: IrBinding) {
    val frame = Frame(request, binding)
    first.putIfAbsent(request.template, frame)
    visited += request.key
    frames.addLast(frame)
  }

  /**
   * Resume siblings after a subtree finishes. Let ordinary cycle detection handle repeated keys.
   */
  fun next(): IrTypeKey? {
    while (frames.isNotEmpty()) {
      val frame = frames.last()
      if (!frame.dependencies.hasNext()) {
        first.remove(frame.request.template, frame)
        frames.removeLast()
        continue
      }

      val key = frame.request.substitute(frame.dependencies.next().typeKey)
      if (!key.hasTypeArgs || key.type.isNullable()) {
        continue
      }

      if (key !in visited) {
        return key
      }
    }

    return null
  }

  /** Allow a growing prefix to reach an explicit binding or a constrained generic provider. */
  private fun ClassRequest.outgrows(previous: ClassRequest): Boolean {
    val size = previous.key.type.classTypeSize()
    val nodes = maxOf(size.nodes, declared.nodes) + EXTRA_TYPE_NODES
    val depth = maxOf(size.depth, declared.depth) + EXTRA_TYPE_DEPTH
    val next = key.type.classTypeSize(nodes)
    return next.nodes > nodes || next.depth > depth
  }

  /**
   * Check whether a wrapped input can return to its own position. Plain copies can only rotate
   * arguments. Each visit gets its own positions so a reset can discard a previous value.
   */
  fun grows(child: ClassRequest, stopsAtProvider: (IrTypeKey) -> Boolean): Boolean {
    val start = first[child.template] ?: return false
    if (!child.outgrows(start.request)) {
      return false
    }

    val edges = sortedMapOf<Int, SortedSet<Int>>()
    val wrapped = mutableListOf<Pair<Int, Int>>()

    fun slots(request: ClassRequest) =
      IntArray(request.type.arguments.size) {
        val id = edges.size
        edges[id] = sortedSetOf()
        id
      }

    val result = slots(child)
    var outputs = result
    val projections = ArrayDeque<Int>()
    for (frame in frames.asReversed()) {
      // Box<T>(value: T) selects the argument written by its caller. Following
      // A<X> -> Box<A<List<X>>> -> A<List<X>> leaves only the List around X.
      var written = frame.current.subject() ?: return true
      while (written.classifier !is IrTypeParameterSymbol && projections.isNotEmpty()) {
        val index = projections.removeLast()
        written = written.arguments.getOrNull(index)?.typeOrNull as? IrSimpleType ?: return true
      }

      val parameter = written.classifier as? IrTypeParameterSymbol
      if (parameter != null) {
        projections.addLast(parameter.owner.index)
        continue
      }

      if (written.arguments.size != outputs.size) {
        return true
      }

      val inputs = slots(frame.request)
      for ((index, argument = value) in written.arguments.withIndex()) {
        val type = argument.typeOrNull as? IrSimpleType ?: return true
        val symbols = mutableSetOf<IrTypeParameterSymbol>()
        type.collectTypeParameters(symbols)

        for (symbol in symbols) {
          val input = inputs.getOrNull(symbol.owner.index) ?: return true
          val output = outputs[index]
          edges.getValue(input).add(output)
          if (type.classifier !is IrTypeParameterSymbol) {
            wrapped += input to output
          }
        }
      }

      // Only close a return through a declaration this request has outgrown.
      val returns = frame.request.template == child.template && child.outgrows(frame.request)
      if (returns && !stopsAtProvider(frame.current)) {
        for (index in result.indices) {
          edges.getValue(result[index]).add(inputs[index])
        }
      }

      if (frame === start) {
        break
      }

      outputs = inputs
    }

    if (wrapped.isEmpty()) {
      return false
    }

    val component = edges.computeStronglyConnectedComponents().componentOf
    return wrapped.any { [from, to] -> component[from] == component[to] }
  }
}
