// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.ir

import dev.zacsweers.metro.compiler.MetroOptions
import dev.zacsweers.metro.compiler.ir.graph.MAX_INLINE_BINDING_DEPTH

/** Limits for splitting generated functions. Traced functions need room for instrumentation. */
internal class FunctionChunkingLimits(options: MetroOptions, runtimeTracingEnabled: Boolean) {
  private val factor =
    options.functionChunkingFactor
      ?: if (runtimeTracingEnabled) {
        0.8f
      } else {
        1f
      }

  val statementsPerInitFun = scale(options.statementsPerInitFun)

  // Sizes below two disable chunking.
  val multibindingChunkSize = scale(options.multibindingChunkSize, minimum = 2)
  val multibindingGetterThreshold = scale(options.multibindingGetterThreshold)
  val maxInlineBindingDepth = scale(MAX_INLINE_BINDING_DEPTH)

  private fun scale(value: Int, minimum: Int = 1): Int {
    if (value < minimum || factor == 1f) {
      return value
    }

    return (value * factor).toInt().coerceAtLeast(minimum)
  }
}
