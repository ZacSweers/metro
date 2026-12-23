// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler

import dev.zacsweers.metro.compiler.graph.identity.AnnotationIdentity
import dev.zacsweers.metro.compiler.graph.identity.AnnotationValueIdentity
import dev.zacsweers.metro.compiler.graph.identity.Nullability
import dev.zacsweers.metro.compiler.graph.identity.TypeArgumentIdentity
import dev.zacsweers.metro.compiler.graph.identity.TypeIdentity as TypeSignature
import okio.utf8Size
import org.jetbrains.kotlin.name.ClassId
import org.jetbrains.kotlin.name.Name

/** Each scope can supply the instance. All wrappers request the same key for their class. */
internal fun syntheticScopedQualifierName(contributingClassId: ClassId): String =
  "metro_scoped_${contributingClassId.asString()}"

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

  return copy(
    arguments = listOf(AnnotationValueIdentity.ClassLiteral(TypeSignature.Class(classId))),
  )
}

/** Keep the original digest input for class types so existing factory names stay stable. */
private fun TypeSignature.encodeForProviderName(): String {
  if (this !is TypeSignature.Class) {
    return encoded
  }

  val projections = arguments.map { argument ->
    when (argument) {
      TypeArgumentIdentity.Star -> "*"
      is TypeArgumentIdentity.Projection ->
        generatedNameIdentity(
          argument.variance.name.lowercase(),
          argument.type.encodeForProviderName(),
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
  boundType: () -> TypeSignature?,
  qualifier: (() -> AnnotationIdentity)?,
  mapKey: (() -> AnnotationIdentity)?,
  maxBytes: Int,
  wrapsSingleBinding: Boolean = false,
): Name {
  // An older graph passes constructor dependencies to a single binding's factory. A wrapper can
  // have the same JVM descriptor but expects the shared instance. Keep both entry points distinct.
  val functionName =
    if (wrapsSingleBinding) {
      "${legacyName}Wrapper"
    } else {
      legacyName
    }
  val factorySuffix = MetroIds.StringNames.METRO_FACTORY
  val legacyFactoryName = functionName.capitalizeUS() + factorySuffix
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
    if (wrapsSingleBinding) {
      append("Wrapper")
    }
  }
  val parentAndSuffixBytes =
    parentClassId.binaryClassName().utf8Size() +
      1L +
      factorySuffix.length +
      GENERATED_COMPANION_NAME_BYTES
  // Both allocators can append an Int counter.
  // FIR can include two unsigned decimal annotation hashes.
  // IR spells the plain binding prefix "provides".
  // Reserve the same space in both paths so they switch to hashed names together.
  val legacyDisambiguatorBytes =
    if (kind == "scoped") {
      0
    } else {
      (if (qualifier != null) 10 else 0) +
        (if (mapKey != null) 10 else 0) +
        10 +
        (if (kind == "binding") 1 else 0)
    }
  val canonicalProjectedBytes =
    parentAndSuffixBytes + canonicalName.capitalizeUS().utf8Size() + legacyDisambiguatorBytes
  val legacyProjectedBytes =
    parentAndSuffixBytes - factorySuffix.length + legacyFactoryName.utf8Size()
  if (canonicalProjectedBytes <= maxBytes && legacyProjectedBytes <= maxBytes) {
    return Name.identifier(functionName)
  }
  val identity =
    generatedNameIdentity(
      if (wrapsSingleBinding) {
        "contribution-wrapper"
      } else {
        "contribution-provider"
      },
      contributingClassId.asString(),
      scopeClassId.asString(),
      kind,
      boundType()?.encodeForProviderName(),
      qualifier?.invoke()?.encoded,
      mapKey?.invoke()?.encoded,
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
