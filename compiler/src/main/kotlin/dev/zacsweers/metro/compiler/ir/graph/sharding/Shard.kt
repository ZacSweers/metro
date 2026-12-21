// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.ir.graph.sharding

import dev.zacsweers.metro.compiler.NameAllocator
import dev.zacsweers.metro.compiler.ir.IrContextualTypeKey
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.declarations.IrProperty
import org.jetbrains.kotlin.ir.declarations.IrValueParameter

/** Models a generated shard class. */
internal data class Shard(
  val index: Int,
  val shardClass: IrClass,
  val bindings: List<ShardBinding>,
  /** Properties owned by this shard, keyed by binding contextual type key. */
  val properties: Map<IrContextualTypeKey, ShardProperty>,
  /** Graph parameter in the shard constructor. Null for graph-as-shard and independent shards. */
  var graphParam: IrValueParameter?,
  /**
   * Graph property field on the shard class for storing the graph reference. Null for
   * graph-as-shard and for nested shards that don't need the graph after construction.
   */
  var graphProperty: IrProperty?,
  /** True if this shard is the graph class itself (no nested shard class). */
  val isGraphAsShard: Boolean,
  /** Shared by binding properties and their initializer getters. */
  val propertyNameAllocator: NameAllocator,
  /** Name allocator for nested classes in this shard (e.g., SwitchingProvider). */
  val classNameAllocator: NameAllocator,
)
