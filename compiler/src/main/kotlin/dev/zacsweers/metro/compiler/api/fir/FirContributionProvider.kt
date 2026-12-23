// Copyright (C) 2025 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.api.fir

import dev.zacsweers.metro.compiler.api.ContributionProvider
import org.jetbrains.kotlin.fir.extensions.FirDeclarationPredicateRegistrar

/** A contribution provider that can register FIR predicates and recognize binary hints. */
public fun interface FirContributionProvider : ContributionProvider {
  /** Register predicates for source declarations used during discovery. */
  public fun FirDeclarationPredicateRegistrar.registerPredicates() {}

  /**
   * Copy discoveries needed for IR graph merging after FIR resolves annotations. Include every
   * scope since dynamic graphs can first appear in IR. Keep FIR symbols and sessions out of the
   * returned provider. Generated declarations that Metro discovers directly in IR can skip this.
   */
  public fun snapshotForIr(): ContributionProvider? = null
}
