// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.api

import dev.zacsweers.metro.compiler.api.fir.FirContributionProvider
import org.jetbrains.kotlin.fir.FirSession
import org.jetbrains.kotlin.fir.extensions.FirDeclarationPredicateRegistrar
import org.jetbrains.kotlin.fir.extensions.predicate.LookupPredicate
import org.jetbrains.kotlin.fir.extensions.predicateBasedProvider
import org.jetbrains.kotlin.fir.symbols.impl.FirRegularClassSymbol
import org.jetbrains.kotlin.name.ClassId
import org.jetbrains.kotlin.name.FqName

/** A platform graph can request common entry points for the first time in IR. */
internal class CommonEntryPoints(private val session: FirSession) : FirContributionProvider {
  private val predicate = LookupPredicate.BuilderContext.annotated(FqName("test.CommonEntryPoint"))

  override fun FirDeclarationPredicateRegistrar.registerPredicates() {
    register(predicate)
  }

  override fun getContributions(scopeClassId: ClassId): List<GraphContribution> =
    snapshotForIr().getContributions(scopeClassId)

  override fun snapshotForIr(): ContributionProvider {
    val entries =
      session.predicateBasedProvider
        .getSymbolsByPredicate(predicate)
        .filterIsInstance<FirRegularClassSymbol>()
        .map { GraphContribution.Supertype(it.classId) }
    val scope = ClassId.fromString("test/CommonScope")
    return ContributionProvider { requested ->
      if (requested == scope) {
        entries
      } else {
        emptyList()
      }
    }
  }
}
