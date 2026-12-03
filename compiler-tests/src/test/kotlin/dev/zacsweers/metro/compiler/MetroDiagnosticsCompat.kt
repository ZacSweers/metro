// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler

import org.jetbrains.kotlin.cli.common.messages.CompilerMessageSeverity
import org.jetbrains.kotlin.compiler.plugin.devkit.AfterAnalysisCheckerCompat
import org.jetbrains.kotlin.compiler.plugin.devkit.backendTestPhase
import org.jetbrains.kotlin.compiler.plugin.devkit.firIdenticalCompat
import org.jetbrains.kotlin.compiler.plugin.devkit.mainFirFilesByTestFileCompat
import org.jetbrains.kotlin.compiler.plugin.devkit.useFailureSuppressorsCompat
import org.jetbrains.kotlin.diagnostics.KtDiagnostic
import org.jetbrains.kotlin.diagnostics.Severity
import org.jetbrains.kotlin.fir.declarations.FirFile
import org.jetbrains.kotlin.test.Constructor
import org.jetbrains.kotlin.test.backend.BlackBoxCodegenSuppressor
import org.jetbrains.kotlin.test.backend.BlackBoxCodegenSuppressor.SuppressionChecker
import org.jetbrains.kotlin.test.backend.handlers.NoIrCompilationErrorsHandler
import org.jetbrains.kotlin.test.backend.ir.IrBackendInput
import org.jetbrains.kotlin.test.builders.RegisteredDirectivesBuilder
import org.jetbrains.kotlin.test.builders.TestConfigurationBuilder
import org.jetbrains.kotlin.test.frontend.fir.FirOutputArtifact
import org.jetbrains.kotlin.test.model.AnalysisHandler
import org.jetbrains.kotlin.test.model.TestFile
import org.jetbrains.kotlin.test.services.PhasedPipelineChecker
import org.jetbrains.kotlin.test.services.TestPhase
import org.jetbrains.kotlin.test.services.TestServices
import org.jetbrains.kotlin.util.capitalizeDecapitalize.toLowerCaseAsciiOnly
import org.jetbrains.kotlin.utils.bind

fun mainFirFilesCompat(info: FirOutputArtifact): Map<TestFile, FirFile> =
  info.mainFirFilesByTestFileCompat

fun severityToStringCompat(severity: Severity): String =
  severity.toCompilerMessageSeverityCompat().toString().toLowerCaseAsciiOnly()

expect fun Severity.toCompilerMessageSeverityCompat(): CompilerMessageSeverity

/** Resolves the diagnostics for a file in a rich IR snapshot. */
expect fun irDiagnosticsForFileCompat(
  info: IrBackendInput,
  file: TestFile,
  testServices: TestServices,
): List<KtDiagnostic>?

val noIrCompilationErrorsHandlerCtor: Constructor<AnalysisHandler<IrBackendInput>> =
  ::NoIrCompilationErrorsHandler

val suppressionCheckerCtor: Constructor<SuppressionChecker> = { SuppressionChecker(it, null) }

// Kotlin 2.5 renamed the final backend phase to CODEGEN.
val backendTestPhase: TestPhase = backendTestPhase

fun TestConfigurationBuilder.useIrDumpFailureSuppressorsCompat() {
  useFailureSuppressorsCompat(
    ::BlackBoxCodegenSuppressor,
    ::PhasedPipelineChecker.bind(backendTestPhase),
  )
}

fun TestConfigurationBuilder.usePhasedPipelineFailureSuppressorCompat() {
  useFailureSuppressorsCompat(::PhasedPipelineChecker)
}

fun RegisteredDirectivesBuilder.firIdenticalCompat() = firIdenticalCompat()

abstract class MetroAfterAnalysisCheckerCompat(testServices: TestServices) :
  AfterAnalysisCheckerCompat(testServices) {
  final override fun check(thereWereFailures: Boolean) {
    checkAfterAnalysis(thereWereFailures)
  }

  abstract fun checkAfterAnalysis(thereWereFailures: Boolean)
}
