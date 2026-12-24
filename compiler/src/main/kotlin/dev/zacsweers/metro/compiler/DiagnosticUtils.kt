// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler

import dev.zacsweers.metro.compiler.graph.reporting.graphReportFileName
import okio.utf8Size

private val separatorsRegex = Regex("[-_]")

internal fun createDiagnosticReportPath(diagnosticKey: String, fileName: String): String {
  return "$diagnosticKey/${fileName.replace(separatorsRegex, "/")}"
}

/**
 * Only dots separate segments in a Kotlin name. Keep the directory layout as long as each segment
 * fits on disk. A long segment needs the same fallback as a flat graph report.
 */
internal fun graphMetadataDumpPath(graphName: String): String {
  val path = graphName.replace('.', '/') + ".kt"
  if (path.splitToSequence('/').any { it.utf8Size() > 255 }) {
    return "graph-metadata/${graphReportFileName(graphName, "kt")}"
  }

  return "graph-metadata/$path"
}
