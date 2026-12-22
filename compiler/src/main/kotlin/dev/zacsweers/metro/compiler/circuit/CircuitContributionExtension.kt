// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.circuit

import dev.zacsweers.metro.compiler.api.GraphContribution
import dev.zacsweers.metro.compiler.api.fir.FirContributionProvider
import dev.zacsweers.metro.compiler.compat.CompatContext
import dev.zacsweers.metro.compiler.fir.MetroFirTypeResolver
import dev.zacsweers.metro.compiler.fir.allSessions
import dev.zacsweers.metro.compiler.fir.annotationsIn
import dev.zacsweers.metro.compiler.fir.cliCached
import dev.zacsweers.metro.compiler.fir.metroFirCaches
import org.jetbrains.kotlin.fir.FirSession
import org.jetbrains.kotlin.fir.extensions.FirDeclarationPredicateRegistrar
import org.jetbrains.kotlin.fir.extensions.predicateBasedProvider
import org.jetbrains.kotlin.fir.symbols.impl.FirNamedFunctionSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirRegularClassSymbol
import org.jetbrains.kotlin.name.ClassId

/**
 * Contribution extension that provides metadata for Circuit-generated factories to Metro's
 * dependency graph merging.
 */
public class CircuitContributionExtension(
  private val session: FirSession,
  private val compatContext: CompatContext,
) : FirContributionProvider {

  private val annotatedSymbols by session.cliCached {
    val symbols =
      session.allSessions.flatMap {
        val symbols = it.circuitFirSymbols ?: return@flatMap emptyList()
        it.predicateBasedProvider.getSymbolsByPredicate(symbols.injectPredicate)
      }
    val classes = symbols.filterIsInstance<FirRegularClassSymbol>()
    val functions =
      symbols.filterIsInstance<FirNamedFunctionSymbol>().filter { it.callableId.classId == null }
    classes to functions
  }

  override fun FirDeclarationPredicateRegistrar.registerPredicates() {
    session.circuitFirSymbols?.let { register(it.injectPredicate) }
  }

  override fun getContributions(
    scopeClassId: ClassId,
  ): List<GraphContribution> {
    val typeResolverFactory = session.metroFirCaches.typeResolverFactory
    val contributions = mutableListOf<GraphContribution>()

    val (annotatedClasses, annotatedFunctions) = annotatedSymbols

    // Process annotated classes
    for (classSymbol in annotatedClasses) {
      val typeResolver = typeResolverFactory.create(classSymbol) ?: continue
      for (target in CircuitCodegenTarget.entries) {
        val contribution =
          computeContributionForClass(classSymbol, scopeClassId, typeResolver, target)
        if (contribution != null) {
          contributions.add(contribution)
        }
      }
    }

    // Process annotated functions
    for (function in annotatedFunctions) {
      val typeResolver = with(compatContext) { typeResolverFactory.create(function) } ?: continue
      for (target in CircuitCodegenTarget.entries) {
        val contribution =
          computeContributionForFunction(function, scopeClassId, typeResolver, target)
        if (contribution != null) {
          contributions.add(contribution)
        }
      }
    }

    return contributions
  }

  private fun computeContributionForClass(
    classSymbol: FirRegularClassSymbol,
    requestedScopeClassId: ClassId,
    typeResolver: MetroFirTypeResolver,
    target: CircuitCodegenTarget,
  ): GraphContribution? {
    val annotation =
      classSymbol.annotationsIn(session, setOf(target.injectAnnotation)).firstOrNull()
        ?: return null

    val scopeClassId =
      annotation.extractCircuitScopeClassId(session, typeResolver, argumentIndex = 1) ?: return null

    if (scopeClassId != requestedScopeClassId) {
      return null
    }

    val factoryClassId = classSymbol.classId.createNestedClassId(target.nestedFactoryName)

    // We can't use symbolProvider here because the MetroContribution class is itself generated
    // (by ContributionsFirGenerator) inside the circuit-generated factory class. During supertype
    // resolution, the symbol may not be resolvable yet due to the two-level generation chain.
    return GraphContribution.GeneratedMarker(factoryClassId, scopeClassId)
  }

  private fun computeContributionForFunction(
    function: FirNamedFunctionSymbol,
    requestedScopeClassId: ClassId,
    typeResolver: MetroFirTypeResolver,
    target: CircuitCodegenTarget,
  ): GraphContribution? {
    val annotation =
      function.annotationsIn(session, setOf(target.injectAnnotation)).firstOrNull() ?: return null

    val scopeClassId =
      annotation.extractCircuitScopeClassId(session, typeResolver, argumentIndex = 1) ?: return null

    if (scopeClassId != requestedScopeClassId) {
      return null
    }

    val factoryClassId =
      ClassId(
        function.callableId.packageName,
        target.functionFactoryName(function.name.asString()),
      )

    // The nested marker may still be unresolved here too.
    return GraphContribution.GeneratedMarker(factoryClassId, scopeClassId)
  }
}
