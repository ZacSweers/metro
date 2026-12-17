// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.ir

import kotlin.test.assertEquals
import org.jetbrains.kotlin.ir.builders.declarations.buildFun
import org.jetbrains.kotlin.ir.declarations.IrSimpleFunction
import org.jetbrains.kotlin.ir.declarations.impl.IrFactoryImpl
import org.jetbrains.kotlin.name.Name
import org.junit.Test

class OverrideDiamondTraversalTest {
  @Test
  fun visitsEachOverriddenFunctionOnce() {
    fun function(vararg parents: IrSimpleFunction): IrSimpleFunction {
      return IrFactoryImpl.buildFun { name = Name.identifier("value") }
        .apply {
          overriddenSymbols = parents.map { it.symbol }
        }
    }

    val root = function()
    val left = function(root)
    val right = function(root)
    val leaf = function(left, right)
    val overrides = leaf.overriddenSymbolsSequence()

    assertEquals(listOf(left.symbol, root.symbol, right.symbol), overrides.toList())
    assertEquals(listOf(left.symbol, root.symbol, right.symbol), overrides.toList())
  }
}
