// Copyright (C) 2025 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.ir

import java.io.File
import org.jetbrains.kotlin.incremental.components.ExpectActualTracker

internal class RecordingExpectActualTracker(
  private val reports: IrReportSink,
  private val delegate: ExpectActualTracker,
) : ExpectActualTracker by delegate {
  override fun report(expectedFile: File, actualFile: File) {
    delegate.report(expectedFile, actualFile)
    reports.logExpectActualReport(expectedFile, actualFile)
  }

  override fun reportExpectOfLenientStub(expectedFile: File) {
    delegate.reportExpectOfLenientStub(expectedFile)
    reports.logExpectActualReport(expectedFile, null)
  }
}
