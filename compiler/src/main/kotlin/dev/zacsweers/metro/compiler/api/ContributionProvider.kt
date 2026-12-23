// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.api

import org.jetbrains.kotlin.name.ClassId
import org.jetbrains.kotlin.name.FqName

/**
 * Describes contributions for one scope. Implementations can supply the same metadata to FIR and
 * IR, including contributions whose classes have yet to be generated. Metro resolves each class in
 * the requesting graph's context.
 */
public fun interface ContributionProvider {
  public fun getContributions(scopeClassId: ClassId): List<GraphContribution>

  /**
   * Additional classpath names on which this scope depends, including marker classes. Metro records
   * these lookups for every graph, even when the provider has no contributions left in the scope.
   */
  public fun lookupFqNames(scopeClassId: ClassId): Collection<FqName> = emptyList()

  /**
   * Does a dependency's [hint] name a direct graph supertype? Check the requested scope as well as
   * the class. Nested scopes and scopes with underscores can share a hint function name.
   */
  public fun isHintedSupertype(
    hint: ContributionHint,
    hasAnnotation: (ClassId) -> Boolean,
  ): Boolean = false
}

/**
 * Represents a contribution hint for a FIR-visible contributing class that should be discoverable
 * across module boundaries.
 *
 * @property contributingClassId The class ID of the FIR-visible contributing class.
 * @property scope The scope class ID this contribution targets.
 */
public data class ContributionHint(val contributingClassId: ClassId, val scope: ClassId)
