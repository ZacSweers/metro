// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.gradle

import dev.zacsweers.metro.gradle.validation.MetroHintScanner
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.provider.ValueSource
import org.gradle.api.provider.ValueSourceParameters

/** Upstream Hilt markers and their target components on the Kotlin compile classpath. */
internal abstract class HiltMarkers : ValueSource<Set<String>, HiltMarkers.Parameters> {
  interface Parameters : ValueSourceParameters {
    val libraries: ConfigurableFileCollection
  }

  override fun obtain(): Set<String> {
    val markers = sortedSetOf<String>()
    for (library in parameters.libraries) {
      if (library.exists()) {
        markers += MetroHintScanner.findHiltMarkers(library)
      }
    }
    return markers
  }
}
