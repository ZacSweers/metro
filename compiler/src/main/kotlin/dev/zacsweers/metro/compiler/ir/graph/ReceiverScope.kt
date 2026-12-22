// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.ir.graph

import dev.zacsweers.metro.compiler.ir.irGetProperty
import dev.zacsweers.metro.compiler.reportCompilerBug
import org.jetbrains.kotlin.ir.builders.IrBuilderWithScope
import org.jetbrains.kotlin.ir.builders.irGet
import org.jetbrains.kotlin.ir.declarations.IrProperty
import org.jetbrains.kotlin.ir.declarations.IrValueDeclaration
import org.jetbrains.kotlin.ir.expressions.IrExpression

/** Where the generated expression runs. Helpers can have a different receiver in the same scope. */
internal sealed class ReceiverScope {
  abstract val graphValue: IrValueDeclaration?
  abstract val shard: Shard?

  /** A graph method uses its own dispatch receiver. */
  data object Graph : ReceiverScope() {
    override val graphValue: IrValueDeclaration? = null
    override val shard: Shard? = null
  }

  /** The constructor can supply the graph directly. Other methods read the shard's graph field. */
  class Shard(
    val field: IrProperty,
    val graphProperty: IrProperty?,
    override val graphValue: IrValueDeclaration? = null,
  ) : ReceiverScope() {
    override val shard: Shard
      get() = this
  }

  /** A switching provider holds its owner, which can itself be a shard. */
  class SwitchingProvider(
    override val shard: Shard?,
    override val graphValue: IrValueDeclaration,
  ) : ReceiverScope()

  fun withGraphValue(value: IrValueDeclaration): ReceiverScope =
    when (this) {
      Graph -> reportCompilerBug("A graph method already has a graph receiver")
      is Shard -> Shard(field, graphProperty, value)
      is SwitchingProvider -> SwitchingProvider(shard, value)
    }

  context(scope: IrBuilderWithScope)
  fun graph(receiver: IrValueDeclaration): IrExpression {
    if (this is Shard && graphValue != null) {
      return scope.irGet(graphValue)
    }

    val current = shard ?: return owner(receiver)
    val property =
      current.graphProperty
        ?: reportCompilerBug("Shard ${current.field.name} has no graph reference")
    return scope.irGetProperty(owner(receiver), property)
  }

  context(scope: IrBuilderWithScope)
  private fun owner(receiver: IrValueDeclaration): IrExpression {
    val value =
      if (this is SwitchingProvider) {
        graphValue
      } else {
        receiver
      }
    return scope.irGet(value)
  }

  context(scope: IrBuilderWithScope)
  fun ancestor(receiver: IrValueDeclaration, chain: List<IrProperty>): IrExpression {
    return chain.fold(graph(receiver)) { value, property -> scope.irGetProperty(value, property) }
  }

  /** Read a local property directly. Cross-shard reads go through the owning graph. */
  context(scope: IrBuilderWithScope)
  fun read(
    receiver: IrValueDeclaration,
    binding: BindingProperty,
    ancestor: IrExpression? = null,
  ): IrExpression {
    val field = binding.shardProperty
    val target =
      when {
        field == null -> ancestor ?: graph(receiver)
        ancestor == null && field === shard?.field -> owner(receiver)
        else -> scope.irGetProperty(ancestor ?: graph(receiver), field)
      }

    return scope.irGetProperty(target, binding.property)
  }
}
