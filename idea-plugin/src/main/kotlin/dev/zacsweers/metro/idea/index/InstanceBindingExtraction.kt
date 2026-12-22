// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.idea.index

import dev.zacsweers.metro.compiler.AnnotationSite
import dev.zacsweers.metro.compiler.MetroOptions
import dev.zacsweers.metro.idea.toKaAnnotationSnapshot
import org.jetbrains.kotlin.analysis.api.KaSession

/** Extracts a factory-provided value with the concrete type of its inherited SAM parameter. */
internal fun CallableParameterView.instanceBindingData(
  session: KaSession,
  options: MetroOptions,
): List<BindingData> =
  with(session) {
    val annotations = metroAnnotations(symbol, options, AnnotationSite.Parameter)
    if (!annotations.isBindsInstance) {
      return@with emptyList()
    }

    val qualifier = annotations.qualifier?.let { toKaAnnotationSnapshot(it) }
    listOf(
      BindingData(
        typeKey(returnType, qualifier),
        BindingData.Kind.BOUND_INSTANCE,
        null,
        null,
        isGraphPrivate = annotations.isGraphPrivate,
      ),
    )
  }
