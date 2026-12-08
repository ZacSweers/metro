// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler

import dev.zacsweers.metro.compiler.ir.MetroIrAnnotation
import kotlin.test.assertFalse
import kotlin.test.assertNull
import org.junit.Test

class MetroAnnotationsTest {
  @Test
  fun emptyAnnotationSetHasNoAssistedAnnotation() {
    val annotations = MetroAnnotations.none<MetroIrAnnotation>()

    assertFalse(annotations.isAssisted)
    assertNull(annotations.assisted)
  }
}
