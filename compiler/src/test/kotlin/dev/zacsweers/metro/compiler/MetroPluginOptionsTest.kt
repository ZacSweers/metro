// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler

import com.google.common.truth.Truth.assertThat
import org.jetbrains.kotlin.name.ClassId
import org.junit.Test

class MetroPluginOptionsTest : MetroCompilerTest() {
  @Test
  fun `configuring one builder leaves the next builder at its defaults`() {
    val configured = optionsBuilder.enabled(false)
    val defaults = optionsBuilder

    assertThat(configured.enabled).isFalse()
    assertThat(defaults.enabled).isTrue()
  }

  @Test
  fun `a debug override only affects the current compilation`() {
    val builder = optionsBuilder.debug(false)
    val first = builder.prepareCompilation(debug = true)
    val second = builder.prepareCompilation()

    assertThat(first.pluginOptions.single { it.optionName == "debug" }.optionValue)
      .isEqualTo("true")
    assertThat(second.pluginOptions.single { it.optionName == "debug" }.optionValue)
      .isEqualTo("false")
  }

  @Test
  fun `custom annotations share one argument and stay local to their builder`() {
    val builder =
      optionsBuilder.customQualifierAnnotations(
        setOf(ClassId.fromString("test/First"), ClassId.fromString("test/Second")),
      )

    val configured = builder.prepareCompilation()
    val defaults = optionsBuilder.prepareCompilation()

    assertThat(configured.pluginOptions.single { it.optionName == "custom-qualifier" }.optionValue)
      .isEqualTo("test/First:test/Second")
    assertThat(defaults.pluginOptions.map { it.optionName }).doesNotContain("custom-qualifier")
  }

  @Test
  fun `an explicit empty function injection override sends an empty argument`() {
    val builder = optionsBuilder.apply { functionInjectAnnotationsOverride = emptySet() }
    val arguments = builder.prepareCompilation().pluginOptions

    assertThat(
        arguments.single { it.optionName == "function-inject-annotations-override" }.optionValue,
      )
      .isEmpty()
  }

  @Test
  fun `each diagnostic level gets its own argument`() {
    val builder = optionsBuilder.apply {
      diagnosticLevels["SUGGEST_CLASS_INJECTION"] = MetroOptions.DiagnosticSeverity.ERROR
      diagnosticLevels["MAP_KEY_WITHOUT_INTO_MAP"] = MetroOptions.DiagnosticSeverity.WARN
    }

    val levels =
      builder
        .prepareCompilation()
        .pluginOptions
        .filter { it.optionName == "diagnostic-level" }
        .map { it.optionValue }

    assertThat(levels)
      .containsExactly("SUGGEST_CLASS_INJECTION:error", "MAP_KEY_WITHOUT_INTO_MAP:warning")
  }

  @Test
  fun `the compiler receives the original limits and explicit factor`() {
    val builder = optionsBuilder.apply {
      functionChunkingFactor = 0.5f
      statementsPerInitFun = 10
      multibindingChunkSize = 12
      multibindingGetterThreshold = 14
    }

    val arguments =
      builder.prepareCompilation().pluginOptions.associate {
        it.optionName to it.optionValue
      }

    assertThat(arguments).containsEntry("function-chunking-factor", "0.5")
    assertThat(arguments).containsEntry("statements-per-init-fun", "10")
    assertThat(arguments).containsEntry("multibinding-chunk-size", "12")
    assertThat(arguments).containsEntry("multibinding-getter-threshold", "14")
  }

  @Test
  fun `the compiler chooses the default factor when tracing is enabled`() {
    val builder = optionsBuilder.apply { enableRuntimeTracing = true }
    val arguments = builder.prepareCompilation().pluginOptions.map { it.optionName }

    assertThat(arguments).doesNotContain("function-chunking-factor")
  }
}
