// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.gradle.validation

import java.io.File
import java.util.zip.ZipInputStream
import okio.FileSystem
import okio.Path
import okio.Path.Companion.toOkioPath
import okio.Path.Companion.toPath
import okio.buffer
import okio.openZip
import okio.source

/**
 * Reads hints from JVM classes directories, jars, and Android AARs. Other runtime artifacts have no
 * JVM hints and are skipped.
 */
internal object MetroHintScanner {
  private val archiveRoot = "/".toPath()

  /**
   * Returns artifact-relative entries suitable for a relocatable report. Only packages in [formats]
   * are searched. Scope IDs use Kotlin's ClassId spelling such as `com/example/Scopes.App`. All
   * paths are read from [fileSystem].
   */
  fun findHints(
    artifact: File,
    scopes: Set<String>,
    formats: Set<HintFormat>,
    fileSystem: FileSystem = FileSystem.SYSTEM,
    hiltNames: Set<String>? = null,
  ): Set<String> {
    val matcher = HintMatcher(scopes, hiltNames)
    return buildSet {
      val scan =
        Scan(formats) { entry, format, hint ->
          if (matcher.matches(format, hint)) {
            add(entry)
          }
        }
      scanArtifact(artifact, fileSystem, scan)
    }
  }

  class HiltMarkerSummary(val entries: Set<String>, val hasWrappers: Boolean)

  /** A marker can become visible to a new component without changing its name. */
  fun findHiltMarkers(artifact: File): HiltMarkerSummary {
    val entries = mutableSetOf<String>()
    var hasWrappers = false
    val scan =
      Scan(setOf(HintFormat.HILT)) { entry, _, hint ->
        val marker = readAggregatedDeps(hint()) ?: return@Scan
        hasWrappers = hasWrappers || marker.hasWrappers

        for (component in marker.components) {
          entries += "$entry $component"
        }
      }
    scanArtifact(artifact, FileSystem.SYSTEM, scan)
    return HiltMarkerSummary(entries, hasWrappers)
  }

  private fun scanArtifact(artifact: File, fileSystem: FileSystem, scan: Scan) {
    val path = artifact.toOkioPath()
    with(fileSystem) {
      val extension = path.name.substringAfterLast('.', "")
      when {
        metadataOrNull(path)?.isDirectory == true -> scanRoot(path, scan)
        extension.equals("jar", ignoreCase = true) -> {
          openZip(path).use { it.scanRoot(archiveRoot, scan) }
        }
        extension.equals("aar", ignoreCase = true) -> {
          openZip(path).use { archive ->
            archive.scanRoot(archiveRoot, scan)
            archive.scanAar(scan)
          }
        }
      }
    }
  }

  /** One artifact's scan settings and matching entries. */
  private class Scan(
    val formats: Set<HintFormat>,
    val visit: (entry: String, format: HintFormat, hint: () -> ByteArray) -> Unit,
  ) {

    fun formatOf(entryName: String): HintFormat? {
      if (!entryName.endsWith(".class")) {
        return null
      }
      return formats.firstOrNull { entryName.startsWith("${it.packagePath}/") }
    }
  }

  /** Uses the same paths and matchers for on-disk classes and archives. */
  private fun FileSystem.scanRoot(root: Path, scan: Scan) {
    for (format in scan.formats) {
      val hints = root / format.packagePath
      if (metadataOrNull(hints)?.isDirectory != true) {
        continue
      }
      for (path in listRecursively(hints)) {
        if (!path.name.endsWith(".class") || !metadata(path).isRegularFile) {
          continue
        }
        val relativeEntry = path.relativeTo(root).segments.joinToString("/")
        scan.visit(relativeEntry, format) { read(path) { readByteArray() } }
      }
    }
  }

  /** AARs store application bytecode in classes.jar and may also include jars under libs/. */
  private fun FileSystem.scanAar(scan: Scan) {
    val classes = archiveRoot / "classes.jar"
    if (metadataOrNull(classes)?.isRegularFile == true) {
      scanAarJar(classes, scan)
    }
    val libs = archiveRoot / "libs"
    if (metadataOrNull(libs)?.isDirectory != true) {
      return
    }
    for (path in listRecursively(libs)) {
      if (!path.name.endsWith(".jar") || !metadata(path).isRegularFile) {
        continue
      }
      scanAarJar(path, scan)
    }
  }

  /**
   * Okio's ZIP filesystem can't open a nested jar for random access. Stream embedded jars from the
   * AAR filesystem. Each entry's source stays open until the owning ZIP stream advances.
   */
  private fun FileSystem.scanAarJar(path: Path, scan: Scan) {
    val jarName = path.relativeTo(archiveRoot).segments.joinToString("/")
    read(path) {
      ZipInputStream(inputStream()).use { nested ->
        while (true) {
          val entry = nested.nextEntry ?: break
          // Directory entries end with a slash, so they never match a class name.
          val format = scan.formatOf(entry.name)
          if (format != null) {
            scan.visit("$jarName!/${entry.name}", format) {
              nested.source().buffer().readByteArray()
            }
          }
          nested.closeEntry()
        }
      }
    }
  }
}
