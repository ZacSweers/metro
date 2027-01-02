// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.graph.reporting

import dev.zacsweers.metro.compiler.graph.identity.AnnotationIdentity
import dev.zacsweers.metro.compiler.graph.identity.AnnotationValueIdentity
import dev.zacsweers.metro.compiler.graph.identity.ConstantKind
import dev.zacsweers.metro.compiler.graph.identity.TypeArgumentIdentity
import dev.zacsweers.metro.compiler.graph.identity.TypeIdentity
import dev.zacsweers.metro.compiler.graph.identity.TypeKeyIdentity

/**
 * Derives a lowerCamel accessor name from a key.
 *
 * The type part joins a class's nested simple names. Type arguments follow `Of` and are joined by
 * `And`, so `Map<String, Int>` becomes `mapOfStringAndInt`. That matches the compiler's name hints.
 * A `Named` qualifier's string value goes in front, so `@Named("api") String` becomes `apiString`.
 * Other qualifiers put their simple name in front, so `@Tags(...) Int` becomes `tagsInt`.
 */
internal fun TypeKeyIdentity.derivedAccessorName(): String =
  (qualifier?.namePart().orEmpty() + type.namePart()).lowerCamel()

/** The resolver has already ruled out types that can't appear in generated Kotlin. */
private fun TypeIdentity.namePart(): String {
  if (this is TypeIdentity.TypeParameter) {
    return name.identifierPart()
  }

  require(this is TypeIdentity.Class)

  val base = classId.substringAfterLast('/').identifierPart()
  if (arguments.isEmpty()) {
    return base
  }

  return arguments.joinToString(separator = "And", prefix = "${base}Of") { argument ->
    when (argument) {
      is TypeArgumentIdentity.Star -> "Star"
      is TypeArgumentIdentity.Projection -> argument.type.namePart()
    }
  }
}

private fun AnnotationIdentity.namePart(): String {
  val name = classId.substringAfterLast('/').substringAfterLast('.')
  val value = arguments.firstOrNull() as? AnnotationValueIdentity.Constant
  if (name == "Named" && value?.kind == ConstantKind.String) {
    val prefix = value.value.identifierPart()
    if (prefix.firstOrNull()?.isLetter() == true) {
      return prefix
    }
  }

  return name.identifierPart()
}

private val NON_IDENTIFIER_CHARS = Regex("[^\\p{L}\\p{Nd}]+")

/** Joins runs of letters and digits in UpperCamel form. */
private fun String.identifierPart(): String =
  split(NON_IDENTIFIER_CHARS)
    .filter { it.isNotEmpty() }
    .joinToString("") { part -> part.replaceFirstChar { it.uppercaseChar() } }

/**
 * Lowercases a leading capital run. An acronym keeps its last capital, so `URLCache` becomes
 * `urlCache`.
 */
private fun String.lowerCamel(): String {
  if (firstOrNull()?.isLetter() != true) {
    return "value$this"
  }

  val capitals = takeWhile { it.isUpperCase() }.length
  if (capitals == length) {
    return lowercase()
  }

  if (capitals <= 1) {
    return replaceFirstChar { it.lowercaseChar() }
  }

  val prefix = capitals - 1
  return take(prefix).lowercase() + drop(prefix)
}
