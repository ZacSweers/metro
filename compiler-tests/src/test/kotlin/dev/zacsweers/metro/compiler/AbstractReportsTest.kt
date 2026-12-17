// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler

import org.jetbrains.kotlin.compiler.plugin.devkit.runners.BackportedFirPhasedDiagnosticTest
import org.jetbrains.kotlin.config.JvmTarget
import org.jetbrains.kotlin.test.directives.ConfigurationDirectives.WITH_STDLIB
import org.jetbrains.kotlin.test.directives.FirDiagnosticsDirectives.DISABLE_GENERATED_FIR_TAGS
import org.jetbrains.kotlin.test.directives.JvmCodegenDirectives.IGNORE_DEXING
import org.jetbrains.kotlin.test.directives.JvmEnvironmentConfigurationDirectives.FULL_JDK
import org.jetbrains.kotlin.test.directives.JvmEnvironmentConfigurationDirectives.JVM_TARGET

/**
 * Base test class for verifying Metro report outputs.
 *
 * This class runs through the full compilation pipeline (FIR + IR) to generate reports without
 * requiring any dump files.
 *
 * Usage:
 * ```kotlin
 * // CHECK_REPORTS: merging-unmatched-exclusions-fir/test/AppGraph
 * // CHECK_REPORTS: merging-unmatched-replacements-ir/test/AppGraph
 *
 * @DependencyGraph
 * interface AppGraph { ... }
 * ```
 *
 * [MetroReportsChecker] compares reports with goldens under `_reports/<fixture-name>/`.
 */
open class AbstractReportsTest :
  BackportedFirPhasedDiagnosticTest(
    {
      configurePlugin()

      useMetaTestConfigurators(::MetroTestConfigurator)

      defaultDirectives {
        JVM_TARGET.with(JvmTarget.JVM_11)
        +FULL_JDK
        +WITH_STDLIB
        +IGNORE_DEXING
        +DISABLE_GENERATED_FIR_TAGS
        commonMetroTestDirectives()
      }
    },
  )
