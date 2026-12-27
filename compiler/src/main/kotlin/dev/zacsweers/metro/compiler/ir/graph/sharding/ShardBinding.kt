// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.ir.graph.sharding

import dev.zacsweers.metro.compiler.ir.IrContextualTypeKey
import dev.zacsweers.metro.compiler.ir.IrTypeKey
import dev.zacsweers.metro.compiler.ir.MemberNamer
import dev.zacsweers.metro.compiler.ir.graph.CacheSlot
import dev.zacsweers.metro.compiler.ir.graph.IrBinding
import dev.zacsweers.metro.compiler.ir.graph.PropertyKind
import org.jetbrains.kotlin.ir.types.IrType
import org.jetbrains.kotlin.name.Name

/** Models a shard binding before its property is created. */
// TODO make this just hold the original binding + extras?
internal data class ShardBinding(
  val binding: IrBinding,
  val typeKey: IrTypeKey,
  val contextKey: IrContextualTypeKey,
  val propertyKind: PropertyKind,
  val irType: IrType,
  val nameHint: Name,
  /** Member kind used by [MemberNamer] when allocating this binding's property name. */
  val kind: MemberNamer.Kind,
  val isScoped: Boolean,
  /** All local and child consumers can use a value getter. Factory arguments still need providers. */
  val onlyValueReads: Boolean = false,
  /** An adapter for an interop provider is a separate property from the Metro provider. */
  val isConvertedProvider: Boolean = false,
  /**
   * True if this binding is a deferred type (i.e., `DelegateFactory` for breaking cycles). Deferred
   * properties are initialized with empty DelegateFactory(), then `setDelegate` is called at the
   * end of the shard's initialization.
   */
  val isDeferred: Boolean = false,
  /**
   * The switching ID for this binding when using switching providers mode. IDs are unique within
   * the synchronous or suspend provider flavor and are only assigned to eligible FIELD properties.
   * Null means this binding does not use a switching provider.
   */
  val switchingId: Int? = null,
  /** Indexed bindings use [switchingId] as their array index. */
  val cacheSlotKind: CacheSlot.Kind? = null,
)
