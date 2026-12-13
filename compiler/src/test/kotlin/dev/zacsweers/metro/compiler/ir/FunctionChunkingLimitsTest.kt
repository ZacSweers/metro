// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.ir

import com.google.common.truth.Truth.assertThat
import dev.zacsweers.metro.compiler.MetroOptions
import org.junit.Test

class FunctionChunkingLimitsTest {
  @Test
  fun `tracing leaves room for instrumentation by default`() {
    val options = MetroOptions()
    val untraced = FunctionChunkingLimits(options, runtimeTracingEnabled = false)
    val traced = FunctionChunkingLimits(options, runtimeTracingEnabled = true)

    assertThat(untraced.statementsPerInitFun).isEqualTo(25)
    assertThat(untraced.multibindingChunkSize).isEqualTo(64)
    assertThat(untraced.multibindingGetterThreshold).isEqualTo(25)
    assertThat(untraced.maxInlineBindingDepth).isEqualTo(64)

    assertThat(traced.statementsPerInitFun).isEqualTo(20)
    assertThat(traced.multibindingChunkSize).isEqualTo(51)
    assertThat(traced.multibindingGetterThreshold).isEqualTo(20)
    assertThat(traced.maxInlineBindingDepth).isEqualTo(51)
  }

  @Test
  fun `an explicit factor scales configured limits once and rounds down`() {
    val options =
      MetroOptions(
        functionChunkingFactor = 1.5f,
        statementsPerInitFun = 3,
        multibindingChunkSize = 5,
        multibindingGetterThreshold = 7,
      )

    for (tracing in listOf(false, true)) {
      val limits =
        FunctionChunkingLimits(options.toBuilder().build(), runtimeTracingEnabled = tracing)
      assertThat(limits.statementsPerInitFun).isEqualTo(4)
      assertThat(limits.multibindingChunkSize).isEqualTo(7)
      assertThat(limits.multibindingGetterThreshold).isEqualTo(10)
      assertThat(limits.maxInlineBindingDepth).isEqualTo(96)
    }
  }

  @Test
  fun `small factors keep enabled limits usable`() {
    val options = MetroOptions(functionChunkingFactor = 0.01f)
    val limits = FunctionChunkingLimits(options, runtimeTracingEnabled = false)

    assertThat(limits.statementsPerInitFun).isEqualTo(1)
    assertThat(limits.multibindingChunkSize).isEqualTo(2)
    assertThat(limits.multibindingGetterThreshold).isEqualTo(1)
    assertThat(limits.maxInlineBindingDepth).isEqualTo(1)
  }

  @Test
  fun `increasing the factor leaves disabled chunking and a zero getter threshold intact`() {
    for (size in listOf(-1, 0, 1)) {
      val options =
        MetroOptions(
          functionChunkingFactor = 2f,
          multibindingChunkSize = size,
          multibindingGetterThreshold = 0,
        )
      val limits = FunctionChunkingLimits(options, runtimeTracingEnabled = false)
      assertThat(limits.multibindingChunkSize).isEqualTo(size)
      assertThat(limits.multibindingGetterThreshold).isEqualTo(0)
    }
  }
}
