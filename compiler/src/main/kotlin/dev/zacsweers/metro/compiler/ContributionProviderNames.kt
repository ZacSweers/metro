// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler

import dev.zacsweers.metro.compiler.graph.identity.AnnotationIdentity
import dev.zacsweers.metro.compiler.graph.identity.AnnotationValueIdentity
import dev.zacsweers.metro.compiler.graph.identity.Nullability
import dev.zacsweers.metro.compiler.graph.identity.TypeArgumentIdentity
import dev.zacsweers.metro.compiler.graph.identity.TypeIdentity
import okio.utf8Size
import org.jetbrains.kotlin.name.ClassId
import org.jetbrains.kotlin.name.Name

/** Length-prefix fields so punctuation in an annotation value cannot change the identity. */
internal fun generatedNameIdentity(vararg parts: String?): String = buildString {
  for (part in parts) {
    if (part == null) {
      append("-1:")
    } else {
      append(part.length)
      append(':')
      append(part)
    }
  }
}

/** Implicit class keys use the contributing class in place of the annotation's sentinel. */
internal fun AnnotationIdentity.withImplicitClassKey(classId: String?): AnnotationIdentity {
  if (classId == null) {
    return this
  }

  return copy(arguments = listOf(AnnotationValueIdentity.ClassLiteral(TypeIdentity.Class(classId))))
}

/** Keep the original digest input for class types so existing factory names stay stable. */
private fun TypeIdentity.providerNameIdentity(): String {
  if (this !is TypeIdentity.Class) {
    return encoded
  }

  val projections = arguments.map { argument ->
    when (argument) {
      TypeArgumentIdentity.Star -> "*"
      is TypeArgumentIdentity.Projection ->
        generatedNameIdentity(
          argument.variance.name.lowercase(),
          argument.type.providerNameIdentity(),
        )
    }
  }

  val nullable = nullability == Nullability.Nullable
  return generatedNameIdentity("type", classId, nullable.toString(), *projections.toTypedArray())
}

/** Descriptive only: the complete, unflattened ClassId is separately included in the digest. */
internal fun ClassId.contributionSimpleName(): String =
  relativeClassName.pathSegments().joinToString("") { it.asString().capitalizeUS() }

/**
 * The legacy FIR and IR paths use different readable provider names. Keep either existing name when
 * it fits, but use one semantic name when shortening is necessary. The factory will append
 * `MetroFactory`, so reserve that suffix and its possible companion before returning the callable.
 */
internal fun contributionProviderFunctionName(
  parentClassId: ClassId,
  legacyName: String,
  contributingClassId: ClassId,
  scopeClassId: ClassId,
  kind: String,
  boundClassId: ClassId?,
  nullable: Boolean,
  boundTypeIdentity: () -> TypeIdentity?,
  qualifierIdentity: (() -> AnnotationIdentity)?,
  mapKeyIdentity: (() -> AnnotationIdentity)?,
  maxBytes: Int,
): Name {
  val factorySuffix = MetroIds.StringNames.METRO_FACTORY
  val legacyFactoryName = legacyName.capitalizeUS() + factorySuffix
  val prefix =
    when (kind) {
      "binding" -> "provide"
      "set" -> "provideIntoSet"
      "map" -> "provideIntoMap"
      "scoped" -> "provideScopedInstance"
      else -> error("Unknown contribution provider kind: $kind")
    }
  val canonicalName = buildString {
    append(prefix)
    append(contributingClassId.contributionSimpleName())
    if (boundClassId != null) {
      append("As")
      if (nullable) append("Nullable")
      append(boundClassId.contributionSimpleName())
    }
  }
  val parentAndSuffixBytes =
    parentClassId.binaryClassName().utf8Size() +
      1L +
      factorySuffix.length +
      GENERATED_COMPANION_NAME_BYTES
  // FIR includes up to two unsigned decimal annotation hashes. IR's legacy allocator can append
  // an Int counter and uses "provides" rather than "provide" for plain bindings. Use the same
  // conservative projection in both paths, including those legacy disambiguators, so one path
  // cannot retain a short spelling while the other has already switched to a hashed name.
  val legacyDisambiguatorBytes =
    if (kind == "scoped") {
      0
    } else {
      (if (qualifierIdentity != null) 10 else 0) +
        (if (mapKeyIdentity != null) 10 else 0) +
        10 +
        (if (kind == "binding") 1 else 0)
    }
  val canonicalProjectedBytes =
    parentAndSuffixBytes + canonicalName.capitalizeUS().utf8Size() + legacyDisambiguatorBytes
  val legacyProjectedBytes =
    parentAndSuffixBytes - factorySuffix.length + legacyFactoryName.utf8Size()
  if (canonicalProjectedBytes <= maxBytes && legacyProjectedBytes <= maxBytes) {
    return Name.identifier(legacyName)
  }
  val identity =
    generatedNameIdentity(
      "contribution-provider",
      contributingClassId.asString(),
      scopeClassId.asString(),
      kind,
      boundTypeIdentity()?.providerNameIdentity(),
      qualifierIdentity?.invoke()?.encoded,
      mapKeyIdentity?.invoke()?.encoded,
      "${contributingClassId.asString()}#${if (kind == "scoped") "scoped-instance" else "<init>"}",
    )
  val factoryName =
    parentClassId
      .createNestedClassId(Name.identifier(canonicalName.capitalizeUS() + factorySuffix))
      .truncate(
        maxLength = maxBytes,
        reservedNestedBytes = GENERATED_COMPANION_NAME_BYTES,
        hashSource = identity,
        requiredSuffix = factorySuffix,
        forceHash = true,
      )
      .shortClassName
  return Name.identifier(factoryName.asString().removeSuffix(factorySuffix).decapitalizeUS())
}
