// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.ir.graph.sharding

import dev.zacsweers.metro.compiler.ir.ClassFactory
import org.jetbrains.kotlin.ir.declarations.IrField
import org.jetbrains.kotlin.ir.declarations.IrProperty

/** A binding and the property generated for it. */
internal data class ShardProperty(
  val property: IrProperty,
  val shardBinding: ShardBinding,
  val scopedConstructor: ScopedConstructor? = null,
)

/** A value getter locks its nullable factory or a dedicated final monitor. */
internal class ScopedConstructor(val factory: ClassFactory.MetroFactory, val lock: IrField)
