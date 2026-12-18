// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler

import org.jetbrains.kotlin.compiler.plugin.devkit.DevKitTestGroup

actual fun DevKitTestGroup.generateExtraTests() {
  val jsExcludes = listOf("interop", "circuit")
  testClass<AbstractJsBoxTest> { model("box", excludeDirsRecursively = jsExcludes) }
  testClass<AbstractJsFastInitBoxTest> { model("box", excludeDirsRecursively = jsExcludes) }
  testClass<AbstractJsContributionProvidersBoxTest> {
    model("box", excludeDirsRecursively = jsExcludes)
  }
  testClass<AbstractJsDiagnosticTest> {
    model("diagnostic", excludeDirsRecursively = jsExcludes + reportGoldenDirs)
  }
}
