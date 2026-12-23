// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler

import org.jetbrains.kotlin.name.ClassId
import org.jetbrains.kotlin.name.StandardClassIds

/** FIR keeps the source expression. IR keeps the value to copy into the consuming graph. */
internal sealed interface ProviderValue<out T> {
  val value: T

  /** The literal's class can differ from the declared return type. */
  class Constant<T>(override val value: T, val classId: ClassId?) : ProviderValue<T>

  /** An object, an enum entry or a class literal requires access to its class. */
  class Reference<T>(override val value: T, val classId: ClassId, val isPublic: Boolean) :
    ProviderValue<T>
}

/**
 * FIR checks whether removing a scope would allow inlining. IR calls this for unscoped providers. A
 * generic provider's body can mention its type parameters. Only a call can supply them.
 */
internal inline fun <T : Any> inlineUnscopedProviderValue(
  hasParameters: Boolean,
  hasTypeParameters: Boolean,
  readValue: () -> ProviderValue<T>?,
): T? {
  if (hasParameters || hasTypeParameters) {
    return null
  }

  val result = readValue() ?: return null

  // IR stores unsigned constants with the same literal kinds as signed integers.
  if (result is ProviderValue.Constant && result.classId in StandardClassIds.unsignedTypes) {
    return null
  }

  if (result is ProviderValue.Reference) {
    // A consuming graph can live in a different module.
    if (!result.isPublic) {
      return null
    }

    // The Array class ID loses the JVM component type and dimensions.
    if (result.classId == StandardClassIds.Array) {
      return null
    }
  }

  return result.value
}
