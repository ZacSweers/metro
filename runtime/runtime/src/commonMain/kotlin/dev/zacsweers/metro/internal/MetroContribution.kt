// Copyright (C) 2025 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.internal

import kotlin.annotation.AnnotationTarget.CLASS
import kotlin.reflect.KClass

/**
 * Marker for generated nested classes for top-level declarations annotated with @Contributes_.
 * Generated binding functions also use this annotation to record their scope and priority.
 */
@Target(CLASS, AnnotationTarget.FUNCTION)
public annotation class MetroContribution(
  val scope: KClass<*>,
  val priority: Int = Int.MIN_VALUE,
)
