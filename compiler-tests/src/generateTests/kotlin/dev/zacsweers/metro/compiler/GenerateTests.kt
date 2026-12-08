// Copyright (C) 2025 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler

import org.jetbrains.kotlin.compiler.plugin.devkit.DevKitTestGroup
import org.jetbrains.kotlin.compiler.plugin.devkit.generateDevKitTestsWithJUnit5

val reportGoldenDirs = listOf("_reports")

/**
 * The `generateTests` Gradle task runs this before the test sources compile.
 * [MetroTestConfigurator] handles compiler version limits.
 *
 * The test data root stays relative to the repository root because the suites embed it in their
 * `@TestMetadata` paths.
 */
fun main() = generateDevKitTestsWithJUnit5 {
  testClass<AbstractBoxTest> { model("box") }
  testClass<AbstractFastInitBoxTest> { model("box") }
  testClass<AbstractContributionProvidersBoxTest> { model("box") }
  testClass<AbstractIrOnlyClassesBoxTest> { model("box") }
  testClass<AbstractOmitRedundantMirrorsIrOnlyClassesBoxTest> { model("box") }

  testClass<AbstractDiagnosticTest> {
    model("diagnostic", excludeDirsRecursively = reportGoldenDirs)
  }

  testClass<AbstractFirDumpTest> { model("dump/fir") }
  testClass<AbstractIrDumpTest> { model("dump/ir") }
  testClass<AbstractReportsTest> {
    model("dump/reports", excludeDirsRecursively = reportGoldenDirs)
  }

  generateExtraTests()
}

expect fun DevKitTestGroup.generateExtraTests()
