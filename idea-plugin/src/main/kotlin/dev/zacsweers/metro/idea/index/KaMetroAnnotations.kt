// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.idea.index

import dev.zacsweers.metro.compiler.AnnotationCollector
import dev.zacsweers.metro.compiler.AnnotationSite
import dev.zacsweers.metro.compiler.MetroAnnotations
import dev.zacsweers.metro.compiler.MetroAnnotations.Kind
import dev.zacsweers.metro.compiler.MetroOptions
import dev.zacsweers.metro.idea.checkCanceledEvery
import dev.zacsweers.metro.idea.forEachBindingAnnotation
import org.jetbrains.kotlin.analysis.api.KaSession
import org.jetbrains.kotlin.analysis.api.annotations.KaAnnotated
import org.jetbrains.kotlin.analysis.api.annotations.KaAnnotation
import org.jetbrains.kotlin.name.ClassId

internal fun KaAnnotated.hasBindingAnnotation(ids: Set<ClassId>): Boolean {
  forEachBindingAnnotation {
    if (it.classId in ids) {
      return true
    }
  }

  return false
}

/**
 * Keep Ka annotations in the current session. Only the selected values enter the index as
 * snapshots.
 */
internal fun KaSession.metroAnnotations(
  annotated: KaAnnotated,
  options: MetroOptions,
  site: AnnotationSite,
  kinds: Set<Kind> = MetroAnnotations.ALL_KINDS,
): MetroAnnotations<KaAnnotation> {
  val classifier = options.annotationClassifier
  var collector: AnnotationCollector<KaAnnotation>? = null

  var index = 0
  annotated.forEachBindingAnnotation { annotation ->
    checkCanceledEvery(index++)
    val id = annotation.classId ?: return@forEachBindingAnnotation

    // A qualifier or map key may require several marker checks on the same annotation class.
    var markers: List<KaAnnotation>? = null
    val kind =
      classifier.classify(site, id, kinds) { requested ->
        val current = markers ?: findClass(id)?.annotations.orEmpty().also { markers = it }
        current.any { it.classId in requested }
      } ?: return@forEachBindingAnnotation

    val current = collector ?: AnnotationCollector<KaAnnotation>().also { collector = it }
    current.add(kind) { annotation }
  }

  return collector?.result() ?: MetroAnnotations.none()
}
