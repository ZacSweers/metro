// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.ir.graph

import dev.zacsweers.metro.compiler.ir.graph.sharding.Shard
import dev.zacsweers.metro.compiler.ir.irGetProperty
import dev.zacsweers.metro.compiler.ir.typeRemapperFor
import dev.zacsweers.metro.compiler.reportCompilerBug
import org.jetbrains.kotlin.ir.builders.IrBuilderWithScope
import org.jetbrains.kotlin.ir.builders.irGet
import org.jetbrains.kotlin.ir.builders.irImplicitCast
import org.jetbrains.kotlin.ir.declarations.IrProperty
import org.jetbrains.kotlin.ir.declarations.IrValueDeclaration
import org.jetbrains.kotlin.ir.expressions.IrExpression
import org.jetbrains.kotlin.ir.irAttribute
import org.jetbrains.kotlin.ir.types.IrType
import org.jetbrains.kotlin.ir.util.parentAsClass

/**
 * Resolves graph and binding reads from a method's dispatch receiver. Each read builds a fresh
 * expression. A helper can use the same scope with its own receiver.
 */
internal sealed class ReceiverScope {
  open val shard: Shard?
    get() = null

  /** A shard's graph parameter or a switching provider's local copy of its owner. */
  open val localReceiver: IrValueDeclaration?
    get() = null

  /** A graph method uses its own dispatch receiver. */
  data object Graph : ReceiverScope()

  /** The constructor can supply the graph directly. Other methods read the shard's graph field. */
  class NestedShard(
    override val shard: Shard,
    override val localReceiver: IrValueDeclaration? = null,
  ) : ReceiverScope()

  /** A switching provider holds its owner, which can itself be a shard. */
  class SwitchingProvider(
    override val shard: Shard?,
    val ownerProperty: IrProperty,
    private val ownerLocal: Lazy<IrValueDeclaration>?,
  ) : ReceiverScope() {
    override val localReceiver: IrValueDeclaration?
      get() = ownerLocal?.value
  }

  fun withLocalReceiver(value: IrValueDeclaration): ReceiverScope =
    when (this) {
      Graph -> reportCompilerBug("A graph method already has a graph receiver")
      is NestedShard -> NestedShard(shard, value)
      is SwitchingProvider -> SwitchingProvider(shard, ownerProperty, lazyOf(value))
    }

  context(scope: IrBuilderWithScope)
  fun graph(receiver: IrValueDeclaration): IrExpression {
    if (this is NestedShard && localReceiver != null) {
      return scope.irGet(localReceiver)
    }

    val current = shard ?: return owner(receiver)
    val property =
      current.graphProperty?.value
        ?: reportCompilerBug("Shard ${current.shardClass.name} has no graph reference")
    return scope.irGetProperty(owner(receiver), property)
  }

  context(scope: IrBuilderWithScope)
  private fun owner(receiver: IrValueDeclaration): IrExpression {
    if (this !is SwitchingProvider) {
      return scope.irGet(receiver)
    }

    val local = localReceiver
    return if (local != null) {
      scope.irGet(local)
    } else {
      scope.irGetProperty(scope.irGet(receiver), ownerProperty)
    }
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

    val read = scope.irGetProperty(target, binding.property)
    if (ancestor != null && field != null) {
      // The parent has already rebound this property's type to the shard's own parameters.
      val owner = binding.property.parentAsClass
      if (owner.typeParameters.isNotEmpty()) {
        read.type = owner.typeRemapperFor(target.type).remapType(read.type)
      }
    }

    // Restore the result type for direct calls and DoubleCheck.lazy, which needs Provider<T>.
    val cacheType = binding.property.cacheReadType ?: return read
    return scope.irImplicitCast(read, cacheType)
  }
}

/** The binding type of a JVM cache whose backing field uses a star projection. */
private var IrProperty.cacheReadType: IrType? by irAttribute(copyByDefault = false)

/** Share the field signature without changing the receiver class or the type used by reads. */
internal fun IrProperty.setJvmCacheType(readType: IrType, storageType: IrType) {
  val field = checkNotNull(backingField)
  // Generic shards rebind their fields to the shard's own type parameters.
  if (parentAsClass.typeParameters.isEmpty()) {
    cacheReadType = readType
    field.type = storageType
  } else {
    field.type = readType
  }
}
