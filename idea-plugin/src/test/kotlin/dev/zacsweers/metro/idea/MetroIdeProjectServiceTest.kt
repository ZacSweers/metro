// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.idea

import com.intellij.openapi.components.service
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import dev.zacsweers.metro.compiler.MetroOptions.DiagnosticSeverity

class MetroIdeProjectServiceTest : BasePlatformTestCase() {
  fun testRepeatedDiagnosticLevelsKeepEveryOverride() {
    project.setMetroOptions(
      "diagnostic-level" to "MAP_KEY_WITHOUT_CONTRIBUTES_INTO_MAP:warning",
      "diagnostic-level" to "SUGGEST_CLASS_INJECTION:error",
    )

    try {
      val options = project.service<MetroIdeProjectService>().state(module).options
      assertEquals(
        mapOf(
          "MAP_KEY_WITHOUT_CONTRIBUTES_INTO_MAP" to DiagnosticSeverity.WARN,
          "SUGGEST_CLASS_INJECTION" to DiagnosticSeverity.ERROR,
        ),
        options.diagnosticLevels,
      )
    } finally {
      project.clearMetroOptions()
    }
  }
}
