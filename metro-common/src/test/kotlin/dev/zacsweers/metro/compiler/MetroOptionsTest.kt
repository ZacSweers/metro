// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler

import com.google.common.truth.Truth.assertThat
import dev.zacsweers.metro.compiler.MetroOptions.DiagnosticSeverity
import kotlin.test.Test
import org.jetbrains.kotlin.name.ClassId

class MetroOptionsTest {
  @Test
  fun `implicit function contributions preserve the explicit injection override`() {
    val custom = ClassId.fromString("test/FunctionInject")
    val options = MetroOptions.buildOptions {
      enableTopLevelFunctionInjection = true
      contributesAsInject = true
      functionInjectAnnotationsOverride = setOf(custom)
    }

    assertThat(options.topLevelFunctionInjectAnnotations).containsExactly(custom)
    assertThat(options.effectiveTopLevelFunctionInjectAnnotations)
      .containsExactly(custom, MetroClassIds.contributesIntoSet, MetroClassIds.contributesIntoMap)
  }

  @Test
  fun `implicit function contributions require both options`() {
    val options = MetroOptions.buildOptions {
      enableTopLevelFunctionInjection = true
      contributesAsInject = false
    }
    val disabled = MetroOptions.buildOptions {
      enableTopLevelFunctionInjection = false
      contributesAsInject = true
    }

    assertThat(options.effectiveTopLevelFunctionInjectAnnotations)
      .containsExactly(MetroClassIds.inject)
    assertThat(disabled.effectiveTopLevelFunctionInjectAnnotations)
      .containsExactly(MetroClassIds.inject)
  }

  @Test
  fun `reusing a builder preserves the options from the first build`() {
    val inject = ClassId.fromString("test/CustomInject")
    val builder =
      MetroOptions.Builder().apply {
        customInjectAnnotations += inject
        diagnosticLevels["EXAMPLE"] = DiagnosticSeverity.WARN
      }

    val options = builder.build()
    builder.customInjectAnnotations.clear()
    builder.diagnosticLevels["EXAMPLE"] = DiagnosticSeverity.ERROR
    builder.enabledLoggers += MetroLogger.Type.CycleDetection

    assertThat(options.customInjectAnnotations).containsExactly(inject)
    assertThat(options.diagnosticLevels).containsExactly("EXAMPLE", DiagnosticSeverity.WARN)
    assertThat(options.enabledLoggers).isEmpty()
  }

  @Test
  fun `changes to supplied annotations and aliases leave built options intact`() {
    val inject = ClassId.fromString("test/FunctionInject")
    val overrides = mutableSetOf(inject)
    val aliases = mutableMapOf("2.5.0-dev" to "2.5.0")
    val options = MetroOptions.buildOptions {
      enableTopLevelFunctionInjection = true
      functionInjectAnnotationsOverride = overrides
      compilerVersionAliases = aliases
    }

    overrides.clear()
    aliases.clear()

    assertThat(options.topLevelFunctionInjectAnnotations).containsExactly(inject)
    assertThat(options.compilerVersionAliases).containsExactly("2.5.0-dev", "2.5.0")
  }
}
