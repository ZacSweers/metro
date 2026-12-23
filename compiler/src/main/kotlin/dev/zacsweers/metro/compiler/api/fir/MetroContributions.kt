// Copyright (C) 2025 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.api.fir

import dev.zacsweers.metro.compiler.GENERATED_COMPANION_NAME_BYTES
import dev.zacsweers.metro.compiler.HASH_SUFFIX_LENGTH
import dev.zacsweers.metro.compiler.MetroIds
import dev.zacsweers.metro.compiler.capitalizeUS
import dev.zacsweers.metro.compiler.decapitalizeUS
import dev.zacsweers.metro.compiler.joinSimpleNamesAndTruncate
import dev.zacsweers.metro.compiler.truncate
import okio.utf8Size
import org.jetbrains.kotlin.backend.common.serialization.cityHash64
import org.jetbrains.kotlin.name.ClassId
import org.jetbrains.kotlin.name.Name

/**
 * Utilities for computing Metro contribution class IDs.
 *
 * These functions allow external extensions to compute the expected `MetroContribution` class ID
 * that Metro will generate for a given contributing class and scope. This is useful for
 * [FirContributionProvider] implementations that need to provide contribution metadata.
 */
public object MetroContributions {

  private const val CONTRIBUTIONS_SUFFIX = "Contributions"

  // Leave room for a stable shortened provider factory and its companion. A holder also needs
  // one scope container. Reserving these before naming their parents bounds the entire binary
  // basename without depending on annotation-resolution or declaration-generation order.
  private val containerReservedBytes =
    1 +
      "P_".length +
      HASH_SUFFIX_LENGTH +
      MetroIds.StringNames.METRO_FACTORY.length +
      GENERATED_COMPANION_NAME_BYTES
  private val holderReservedBytes = 1 + "To_".length + HASH_SUFFIX_LENGTH + containerReservedBytes

  /**
   * Computes the [ClassId] of the `MetroContribution` nested class that Metro will generate for a
   * contributing class with a given scope.
   *
   * For example, given:
   * - `contributingClassId` = `com.example.MyBinding`
   * - `scopeClassId` = `com.example.AppScope`
   *
   * This returns something like:
   * `com.example.MyBinding.MetroContributionToComexampleappScope<hash>`
   *
   * @param contributingClassId The [ClassId] of the class annotated with a contribution annotation
   *   (e.g., `@ContributesBinding`)
   * @param scopeClassId The [ClassId] of the scope class (e.g., `AppScope`)
   * @return The [ClassId] of the generated `MetroContribution` nested class
   */
  public fun metroContributionClassId(
    contributingClassId: ClassId,
    scopeClassId: ClassId,
  ): ClassId {
    val contributionName = metroContributionName(scopeClassId)
    return contributingClassId.createNestedClassId(contributionName)
  }

  /**
   * Computes the [Name] of the `MetroContribution` nested class for a given scope.
   *
   * The name follows the pattern: `MetroContributionTo<ScopeSuffix>`
   *
   * Where `<ScopeSuffix>` is derived from the scope's fully qualified name with segments
   * concatenated and properly cased.
   *
   * @param scopeClassId The [ClassId] of the scope class
   * @return The [Name] of the generated `MetroContribution` nested class
   */
  public fun metroContributionName(scopeClassId: ClassId): Name {
    val suffix = computeScopeSuffix(scopeClassId)
    return metroContributionNameFromSuffix(suffix)
  }

  /**
   * Computes the [Name] of the `MetroContribution` nested class from a scope suffix string.
   *
   * This is a fallback for cases where the scope [ClassId] cannot be resolved (e.g., during
   * incremental compilation or with unresolved references). The suffix should be the simple name of
   * the scope class.
   *
   * @param scopeSuffix The scope suffix string (typically the simple name of the scope class)
   * @return The [Name] of the generated `MetroContribution` nested class
   */
  internal fun metroContributionNameFromSuffix(scopeSuffix: String): Name {
    val contributionName =
      MetroIds.StringNames.METRO_CONTRIBUTION_NAME_PREFIX + "To" + scopeSuffix.capitalizeUS()
    return Name.identifier(contributionName)
  }

  /**
   * Computes the scope suffix used in `MetroContribution` class names.
   *
   * For a scope like `com.example.AppScope`, this returns something like
   * `comExampleAppScopeXXXXXXXX` (with a hash suffix for uniqueness).
   */
  internal fun computeScopeSuffix(scopeClassId: ClassId): String {
    return scopeClassId
      .joinSimpleNamesAndTruncate(separator = "", camelCase = true)
      .asSingleFqName()
      .pathSegments()
      .joinToString(separator = "") { it.identifier.decapitalizeUS() }
  }

  /**
   * Only a top-level contributor with an available name that fits the byte limit can use
   * `<ClassName>Contributions`. Other holders keep a suffix derived from the full class ID.
   */
  internal fun holderClassId(
    contributingClassId: ClassId,
    maxBytes: Int,
    isDeclared: (ClassId) -> Boolean = { false },
  ): ClassId {
    val holderName =
      contributingClassId.relativeClassName.pathSegments().joinToString(
        separator = "",
        postfix = CONTRIBUTIONS_SUFFIX,
      ) {
        it.asString()
      }
    val fits = holderName.utf8Size() + holderReservedBytes <= maxBytes
    if (!contributingClassId.isNestedClass && fits) {
      val holder = ClassId(contributingClassId.packageFqName, Name.identifier(holderName))
      if (!isDeclared(holder)) {
        return holder
      }
    }

    // Independent producers need the full suffix even when the readable prefix gets shortened.
    val identity = "contribution-holder:${contributingClassId.asString()}"
    var attempt = 0
    while (true) {
      val suffix = "_" + "$identity:${attempt++}".cityHash64().toHexString()
      val name = Name.identifier("$holderName$suffix")
      val holder =
        ClassId(contributingClassId.packageFqName, name)
          .truncate(
            maxLength = maxBytes,
            reservedNestedBytes = holderReservedBytes,
            requiredSuffix = suffix,
          )
      if (!isDeclared(holder)) {
        return holder
      }
    }
  }

  /** Allocate names in stable scope order. Check the final IDs since shortening can collide too. */
  internal fun containerScopes(
    contributingClassId: ClassId,
    holder: ClassId,
    scopes: Set<ClassId>,
    maxBytes: Int,
  ): Map<ClassId, ClassId> = buildMap {
    for (scope in scopes.sortedBy { it.asString() }) {
      var attempt = 0
      do {
        val id = containerObjectClassId(contributingClassId, scope, maxBytes, holder, attempt++)
      } while (putIfAbsent(id, scope) != null)
    }
  }

  /** The first candidate is `To<ScopeShortName>`. Resolve collisions with the full scope ID. */
  internal fun containerObjectClassId(
    contributingClassId: ClassId,
    scopeClassId: ClassId,
    maxBytes: Int,
    holder: ClassId = holderClassId(contributingClassId, maxBytes),
    attempt: Int = 0,
  ): ClassId {
    val scopeShortName = scopeClassId.shortClassName.asString()
    val identity =
      "contribution-container:${contributingClassId.asString()}:${scopeClassId.asString()}"
    return holder
      .createNestedClassId(Name.identifier("To$scopeShortName"))
      .truncate(
        maxLength = maxBytes,
        reservedNestedBytes = containerReservedBytes,
        hashSource =
          if (attempt == 0) {
            identity
          } else {
            "$identity:$attempt"
          },
        forceHash = attempt > 0,
      )
  }
}
