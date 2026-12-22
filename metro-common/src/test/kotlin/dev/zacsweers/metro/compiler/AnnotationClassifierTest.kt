// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler

import com.google.common.truth.Truth.assertThat
import dev.zacsweers.metro.compiler.MetroAnnotations.Kind
import kotlin.test.Test
import org.jetbrains.kotlin.name.ClassId

class AnnotationClassifierTest {
  @Test
  fun `a custom provider annotation binds an instance on a factory parameter`() {
    val custom = ClassId.fromString("test/Provides")
    val options = MetroOptions(customProvidesAnnotations = setOf(custom))
    val classifier = options.annotationClassifier

    val callable =
      classifier.classify(AnnotationSite.Callable, custom, MetroAnnotations.ALL_KINDS) { false }
    val parameter =
      classifier.classify(AnnotationSite.Parameter, custom, MetroAnnotations.ALL_KINDS) { false }

    assertThat(callable).isEqualTo(Kind.Provides)
    assertThat(parameter).isEqualTo(Kind.BindsInstance)
  }

  @Test
  fun `a qualifier can also be a map key when only map keys are requested`() {
    val custom = ClassId.fromString("test/Key")
    val markers = setOf(MetroClassIds.qualifier, MetroClassIds.mapKey)
    val classifier = MetroOptions().annotationClassifier

    val kind =
      classifier.classify(AnnotationSite.Callable, custom, setOf(Kind.MapKey)) { ids ->
        markers.any { it in ids }
      }

    assertThat(kind).isEqualTo(Kind.MapKey)
  }
}
