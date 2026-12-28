// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.hilt

import dev.zacsweers.metro.compiler.api.GraphContribution
import dev.zacsweers.metro.compiler.fir.compatContext
import dev.zacsweers.metro.compiler.fir.firValues
import dev.zacsweers.metro.compiler.fir.generators.FirContributionScopes
import dev.zacsweers.metro.compiler.fir.isCli
import dev.zacsweers.metro.compiler.fir.metroFirCaches
import org.jetbrains.kotlin.fir.FirSession
import org.jetbrains.kotlin.fir.extensions.FirDeclarationPredicateRegistrar
import org.jetbrains.kotlin.fir.extensions.FirExtensionSessionComponent
import org.jetbrains.kotlin.fir.extensions.predicate.LookupPredicate.BuilderContext.annotated
import org.jetbrains.kotlin.fir.symbols.impl.FirRegularClassSymbol
import org.jetbrains.kotlin.name.ClassId
import org.jetbrains.kotlin.name.FqName

internal val FirSession.hilt: HiltSessionComponent by FirSession.sessionComponentAccessor()

/** Hints, source generation and graph merging all read the same component mappings. */
internal class HiltSessionComponent(session: FirSession) :
  FirExtensionSessionComponent(session), FirContributionScopes, HiltContributionProvider {
  val installInPredicate by lazy {
    session.compatContext.matchingClasses(annotated(HiltSymbols.InstallIn.asSingleFqName()))
  }

  val componentScopes = HiltComponentScopeMapping(session)
  private val scanner = HiltAggregatedDepsScanner(session)

  val wrappedEntryPoints
    get() = scanner.result.wrappedEntryPoints

  override fun FirDeclarationPredicateRegistrar.registerPredicates() {
    register(installInPredicate)
    register(HiltSymbols.modulePredicate)
    register(HiltSymbols.entryPointPredicate)
  }

  override fun matchesHint(symbol: FirRegularClassSymbol, scope: ClassId): Boolean {
    val resolver = session.metroFirCaches.typeResolverFactory.create(symbol)
    return componentScopes.installInComponents(symbol, resolver).any {
      componentScopes.resolveScope(it) == scope
    }
  }

  override fun getContributions(scopeClassId: ClassId): List<GraphContribution> =
    snapshotForIr().getContributions(scopeClassId)

  override fun lookupFqNames(scopeClassId: ClassId): Collection<FqName> =
    snapshotForIr().lookupFqNames(scopeClassId)

  private val complete = session.firValues<Unit, HiltContributions>()

  /** Retry scopes that FIR hasn't resolved. IDE edits can change any of the mappings. */
  override fun snapshotForIr(): HiltContributions {
    complete.getValueIfComputed(Unit)?.let {
      return it
    }

    val (deps, sharedLookups, wrappedEntryPoints) = scanner.result
    val result = HiltContributions(sharedLookups)
    var cacheable = session.isCli()

    fun scopeOf(component: ClassId): ClassId? {
      result.trackComponent(component)
      val scope = componentScopes.resolveScope(component)
      if (scope == null) {
        cacheable = false
      }

      return scope
    }

    for (dep in deps) {
      for (component in dep.components) {
        val scope = scopeOf(component) ?: continue
        // Keep the lookup even when the marker has no remaining contributions.
        result.track(scope, dep.markerClassId.asSingleFqName())
        result.track(scope, component.asSingleFqName())

        // The marker names its targets as strings. Removing a class can leave the marker intact.
        for (replaced in dep.replaces) {
          result.track(scope, replaced.asSingleFqName())
        }

        for (entry in dep.entryPoints) {
          result.track(scope, entry.asSingleFqName())
          wrappedEntryPoints[entry]?.let { result.track(scope, it.asSingleFqName()) }
          result.add(scope, GraphContribution.Supertype(entry, replaces = dep.replaces))
        }

        for (module in dep.modules) {
          result.track(scope, module.asSingleFqName())
          result.add(
            scope,
            GraphContribution.BindingContainer(module, replaces = dep.replaces),
          )
        }
      }
    }

    for (installIn in componentScopes.inRoundInstallIns) {
      for (component in installIn.components) {
        val scope = scopeOf(component) ?: continue
        if (installIn.isEntryPoint) {
          result.add(scope, GraphContribution.Supertype(installIn.classId))
        }

        if (installIn.isModule) {
          result.add(
            scope,
            GraphContribution.BindingContainer(installIn.classId),
          )
        }
      }
    }

    return if (cacheable) {
      complete.getValue(Unit, result)
    } else {
      result
    }
  }
}
