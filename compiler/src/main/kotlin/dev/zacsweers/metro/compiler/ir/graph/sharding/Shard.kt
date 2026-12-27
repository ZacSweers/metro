// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.ir.graph.sharding

import dev.zacsweers.metro.compiler.NameAllocator
import dev.zacsweers.metro.compiler.ir.IrContextualTypeKey
import dev.zacsweers.metro.compiler.ir.graph.ShardLayout
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.declarations.IrProperty
import org.jetbrains.kotlin.ir.declarations.IrValueParameter

/** A shard's declarations. Small graphs store all properties on the graph itself. */
internal class Shard(
  val index: Int,
  val shardClass: IrClass,
  val layout: ShardLayout,
  /** The field on the graph that holds this shard. Null when the graph is the shard. */
  val field: IrProperty? = null,
  val properties: Properties,
  /** Graph parameter in the shard constructor. Null for graph-as-shard and independent shards. */
  val graphParam: IrValueParameter? = null,
  /**
   * Allocate the graph field when a route outside the constructor first needs it. A constructor can
   * pass its parameter to a helper without storing it on the shard.
   */
  val graphProperty: Lazy<IrProperty>? = null,
  /** Shared by binding properties and their initializer getters. */
  val propertyNameAllocator: NameAllocator,
  /** Name allocator for nested classes in this shard (e.g., SwitchingProvider). */
  val classNameAllocator: NameAllocator,
) {
  /** A constructor-local dispatcher can still initialize a cache field on this shard. */
  class SwitchingFields(val dispatcher: IrProperty?, val cache: IrProperty?)

  class Properties(
    val synchronous: SwitchingFields?,
    val suspending: SwitchingFields?,
    /** Properties owned by this shard, keyed by binding contextual type key. */
    val bindings: Map<IrContextualTypeKey, ShardProperty>,
  )

  val isGraphAsShard: Boolean = field == null

  val bindings: List<ShardBinding>
    get() = layout.bindings
}
