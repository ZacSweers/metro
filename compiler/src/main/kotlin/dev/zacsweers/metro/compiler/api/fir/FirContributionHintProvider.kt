// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.api.fir

import dev.zacsweers.metro.compiler.api.ContributionHint
import org.jetbrains.kotlin.fir.extensions.FirDeclarationPredicateRegistrar
import org.jetbrains.kotlin.name.ClassId

/**
 * Extension point for contribution hint providers.
 *
 * Contribution hints are top-level FIR functions used by downstream modules to discover contributed
 * classes. They stay in FIR even when Metro generates hidden classes in IR because the current hint
 * lookup model depends on package-level callable discovery.
 */
public fun interface FirContributionHintProvider {

  /** Register predicates needed to compute [getContributionHints]. */
  public fun FirDeclarationPredicateRegistrar.registerPredicates() {}

  /**
   * Returns contribution hints for classes generated or discovered by this extension.
   *
   * Every contributing class returned here must be visible in FIR. An implementation that completes
   * the class in IR must also extend [MetroFirDeclarationGenerationExtension], generate a FIR
   * declaration shell with the same [ClassId], and register it with
   * [dev.zacsweers.metro.compiler.api.MetroExtensionRegistrar.firDeclarations].
   */
  public fun getContributionHints(): List<ContributionHint>
}
