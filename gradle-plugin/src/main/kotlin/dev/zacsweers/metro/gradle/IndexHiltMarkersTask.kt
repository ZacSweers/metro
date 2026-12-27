// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.gradle

import dev.zacsweers.metro.gradle.validation.MetroHintScanner
import org.gradle.api.DefaultTask
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.Classpath
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.TaskAction

/**
 * Records each upstream Hilt aggregation marker and the components it targets. Changes to this set
 * recompile the consumer. Edits within an existing component still use the compiler's lookups.
 */
@CacheableTask
internal abstract class IndexHiltMarkersTask : DefaultTask() {
  @get:Classpath abstract val classpath: ConfigurableFileCollection

  @get:OutputFile abstract val outputFile: RegularFileProperty

  @TaskAction
  fun index() {
    val markers = sortedSetOf<String>()
    for (file in classpath) {
      if (file.exists()) {
        markers += MetroHintScanner.findHiltMarkers(file)
      }
    }

    outputFile.get().asFile.writeText(markers.joinToString("\n"))
  }
}
