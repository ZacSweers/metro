// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.ir

import dev.zacsweers.metro.compiler.CompilerReportWriter
import java.io.File
import java.io.Flushable
import org.jetbrains.kotlin.incremental.components.Position
import org.jetbrains.kotlin.incremental.components.ScopeKind

/**
 * Batches log and tracker entries for one IR fragment. The compilation's [CompilerReportWriter]
 * owns the file index and writes each header once across fragments.
 */
internal class IrReportSink(private val writer: CompilerReportWriter) : Flushable {
  private val log = Report("log.txt")
  private val lookups = Report("lookups.csv", "file,position,scopeFqName,scopeKind,name")
  private val expectActual = Report("expectActualReports.csv", "expected,actual")

  fun write(name: String, text: String) {
    writer.write(name, text)
  }

  fun log(message: String) {
    log.append("$message\n")
  }

  fun logLookup(
    filePath: String,
    position: Position,
    scopeFqName: String,
    scopeKind: ScopeKind,
    name: String,
  ) {
    lookups.append(
      "\n${filePath.substringAfterLast(File.separatorChar)},${position.line}:${position.column},$scopeFqName,$scopeKind,$name",
    )
  }

  fun logExpectActualReport(expectedFile: File, actualFile: File?) {
    expectActual.append("\n${expectedFile.name},${actualFile?.name}")
  }

  override fun flush() {
    log.flush()
    lookups.flush()
    expectActual.flush()
  }

  private inner class Report(private val name: String, private val header: String = "") {
    private val entries = StringBuilder()

    @Synchronized
    fun append(entry: String) {
      entries.append(entry)
      if (entries.length >= DEFAULT_BUFFER_SIZE) {
        flush()
      }
    }

    @Synchronized
    fun flush() {
      if (entries.isEmpty()) {
        return
      }

      writer.append(name, entries.toString(), header)
      entries.clear()
    }
  }
}
