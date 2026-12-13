// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class MetroPluginOptionsTest : MetroCompilerTest() {
  @Test
  fun `the compiler receives the original limits and explicit factor`() {
    val options = MetroOptions.buildOptions {
      functionChunkingFactor = 0.5f
      statementsPerInitFun = 10
      multibindingChunkSize = 12
      multibindingGetterThreshold = 14
    }

    val arguments =
      prepareCompilation(options = options).pluginOptions.associate {
        it.optionName to it.optionValue
      }

    assertThat(arguments).containsEntry("function-chunking-factor", "0.5")
    assertThat(arguments).containsEntry("statements-per-init-fun", "10")
    assertThat(arguments).containsEntry("multibinding-chunk-size", "12")
    assertThat(arguments).containsEntry("multibinding-getter-threshold", "14")
  }

  @Test
  fun `the compiler chooses the default factor when tracing is enabled`() {
    val options = MetroOptions(enableRuntimeTracing = true)
    val arguments = prepareCompilation(options = options).pluginOptions.map { it.optionName }

    assertThat(arguments).doesNotContain("function-chunking-factor")
  }
}
