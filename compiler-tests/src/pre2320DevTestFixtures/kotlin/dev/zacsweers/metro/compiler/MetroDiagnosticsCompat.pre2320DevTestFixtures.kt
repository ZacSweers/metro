// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler

import org.jetbrains.kotlin.cli.common.messages.AnalyzerWithCompilerReport
import org.jetbrains.kotlin.cli.common.messages.CompilerMessageSeverity
import org.jetbrains.kotlin.diagnostics.Severity

actual fun Severity.toCompilerMessageSeverityCompat(): CompilerMessageSeverity =
  AnalyzerWithCompilerReport.convertSeverity(this)
