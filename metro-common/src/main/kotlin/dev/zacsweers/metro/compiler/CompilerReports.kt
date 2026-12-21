// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler

import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import java.nio.file.StandardOpenOption.APPEND
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock
import kotlin.io.path.bufferedWriter
import kotlin.io.path.createDirectories
import kotlin.io.path.createFile
import kotlin.io.path.createParentDirectories
import kotlin.io.path.deleteIfExists
import kotlin.io.path.isRegularFile
import kotlin.io.path.isSymbolicLink
import kotlin.io.path.readText

private const val INDEX = ".metro-report-files"

/**
 * Shares a report index and output files across every FIR session and IR fragment in a compilation.
 */
public class CompilerReportWriter(private val directory: Path) {
  private val lock = ReentrantLock()
  private val index = directory.resolve(INDEX)
  private val files = mutableMapOf<String, Path>()

  init {
    directory.createDirectories()
    for (report in directory.compilerReportFiles().orEmpty()) {
      report.deleteIfExists()
    }

    index.deleteIfExists()
    index.createFile()
  }

  public fun write(name: String, text: String) {
    lock.withLock {
      file(name).bufferedWriter().use { it.write(text) }
    }
  }

  /** Appends a complete entry. Only the first entry in a compilation writes the header. */
  public fun append(name: String, text: String, header: String = "") {
    lock.withLock {
      val firstEntry = name !in files
      file(name).bufferedWriter(options = arrayOf(APPEND)).use { writer ->
        if (firstEntry) {
          writer.write(header)
        }

        writer.write(text)
      }
    }
  }

  private fun file(name: String): Path {
    return files.getOrPut(name) {
      val file = requireNotNull(directory.reportPath(name)) { "Invalid Metro report path '$name'" }
      file.createParentDirectories()
      index.bufferedWriter(options = arrayOf(APPEND)).use { it.write("$name\u0000") }
      file.deleteIfExists()
      file.createFile()
    }
  }
}

/** Lists the files recorded by this compilation. Older compilers leave no index. */
public fun Path.compilerReportFiles(): List<Path>? {
  val index = resolve(INDEX)
  if (!index.isRegularFile(NOFOLLOW_LINKS)) {
    return null
  }

  // NUL terminates each path so an interrupted write can't identify a different file.
  return index.readText().split('\u0000').dropLast(1).distinct().mapNotNull { name ->
    reportPath(name)?.takeIf { it.isRegularFile(NOFOLLOW_LINKS) }
  }
}

/**
 * Keeps indexed paths inside the destination even if someone has replaced a directory with a link.
 */
private fun Path.reportPath(name: String): Path? {
  val relative = fileSystem.getPath(name)
  if (relative.root != null) {
    return null
  }

  var file = this
  for (part in relative) {
    file = file.resolve(part)
    if (part.toString() == ".." || file.isSymbolicLink()) {
      return null
    }
  }

  return file
}
