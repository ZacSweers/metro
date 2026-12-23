// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.graph.reporting

import okio.ByteString.Companion.encodeUtf8
import okio.utf8Size

/**
 * Hyphens separate name segments in flat reports. Hash names that contain a literal hyphen or
 * exceed the filesystem's filename limit.
 */
public fun graphReportFileName(graphName: String, extension: String, prefix: String = ""): String {
  val fileName = "$prefix${graphName.replace('.', '-')}.$extension"
  if ('-' !in graphName && fileName.utf8Size() <= 255) {
    return fileName
  }

  return "$prefix${graphName.encodeUtf8().sha256().hex()}.$extension"
}
