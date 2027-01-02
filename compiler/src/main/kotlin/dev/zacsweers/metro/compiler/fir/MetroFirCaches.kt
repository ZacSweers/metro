// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.fir

import dev.zacsweers.metro.compiler.MetroAnnotations
import dev.zacsweers.metro.compiler.fir.generators.injectedFunctionClassId
import dev.zacsweers.metro.compiler.metroAnnotations
import kotlin.properties.ReadOnlyProperty
import org.jetbrains.kotlin.fir.FirSession
import org.jetbrains.kotlin.fir.caches.FirCache
import org.jetbrains.kotlin.fir.caches.firCachesFactory
import org.jetbrains.kotlin.fir.declarations.FirFile
import org.jetbrains.kotlin.fir.extensions.FirExtensionSessionComponent
import org.jetbrains.kotlin.fir.extensions.predicateBasedProvider
import org.jetbrains.kotlin.fir.resolve.providers.firProvider
import org.jetbrains.kotlin.fir.resolve.providers.symbolProvider
import org.jetbrains.kotlin.fir.symbols.FirBasedSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirClassLikeSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirClassSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirFunctionSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirNamedFunctionSymbol
import org.jetbrains.kotlin.name.ClassId

/** Shares lookups across Metro's generators and checkers for the lifetime of one FIR session. */
internal class MetroFirCaches(session: FirSession) : FirExtensionSessionComponent(session) {
  private val resolversByFile: FirCache<FirFile, MetroFirTypeResolver, Nothing?> =
    session.firCachesFactory.createCache { file, _ -> MetroFirTypeResolver.forFile(session, file) }

  val typeResolverFactory = MetroFirTypeResolver.createFactory(session)

  // Resolving wrappers while enumerating top-level IDs would re-enter Kotlin's symbol provider.
  val contributingFunctionClassIds by session.cliCached {
    if (session.metroFirBuiltIns.options.enableTopLevelFunctionInjection) {
      session.predicateBasedProvider
        .getSymbolsByPredicate(session.predicates.functionContributionPredicate)
        .filterIsInstance<FirNamedFunctionSymbol>()
        .filter { it.callableId.classId == null }
        .map { it.injectedFunctionClassId }
    } else {
      emptyList()
    }
  }

  fun contributingFunctionWrapper(id: ClassId): FirClassSymbol<*>? {
    val wrapper = session.symbolProvider.getClassLikeSymbolByClassId(id) as? FirClassSymbol<*>
    return wrapper?.takeIf { it.injectedFunctionSource != null }
  }

  fun contributingFunctionWrappers(): List<FirClassSymbol<*>> =
    contributingFunctionClassIds.mapNotNull(::contributingFunctionWrapper)

  private val allSessions by lazy { session.allSessions }

  /** Supertype lookup falls back to file imports after it has searched enclosing classes. */
  fun fileResolverFor(symbol: FirClassLikeSymbol<*>): MetroFirTypeResolver? {
    // Each FirProviderImpl can look up a file in O(1). KMP can have several providers.
    val file =
      allSessions.firstNotNullOfOrNull {
        it.firProvider.getFirClassifierContainerFileIfAny(symbol)
      } ?: return null

    return resolversByFile.getValue(file, null)
  }

  fun fileResolverFor(symbol: FirFunctionSymbol<*>): MetroFirTypeResolver? {
    val file =
      allSessions.firstNotNullOfOrNull {
        it.firProvider.getFirCallableContainerFile(symbol)
      } ?: return null

    return resolversByFile.getValue(file, null)
  }

  val annotations: FirCache<FirBasedSymbol<*>, MetroAnnotations<MetroFirAnnotation>, Nothing?> =
    session.firCachesFactory.createCache { symbol, _ ->
      symbol.metroAnnotations(session, MetroAnnotations.ALL_KINDS)
    }
}

internal val FirSession.metroFirCaches: MetroFirCaches by FirSession.sessionComponentAccessor()

/**
 * The CLI finishes indexing annotations before the generators query them. IDE read actions can
 * discover more symbols between requests, so each one needs a fresh result.
 */
internal fun <T : Any> FirSession.cliCached(compute: () -> T): ReadOnlyProperty<Any?, T> {
  if (isIde()) {
    return ReadOnlyProperty { _, _ -> compute() }
  }

  return firCached(compute)
}

/** Defers lookups until every session component has been registered. */
private fun <T : Any> FirSession.firCached(compute: () -> T): ReadOnlyProperty<Any?, T> {
  val cache: FirCache<Unit, T, Nothing?> = firCachesFactory.createCache { _, _ -> compute() }
  return ReadOnlyProperty { _, _ -> cache.getValue(Unit, null) }
}

/**
 * Publishes a result computed during an earlier callback. Callers can retry incomplete lookups
 * without retaining a callback's resolver in the session.
 */
internal fun <K : Any, V : Any> FirSession.firValues(): FirCache<K, V, V> =
  firCachesFactory.createCache { _, value ->
    value
  }

internal inline fun <K : Any, V : Any> FirCache<K, V, V>.getOrCompute(
  key: K,
  compute: () -> V?,
): V? {
  getValueIfComputed(key)?.let {
    return it
  }
  val value = compute() ?: return null
  return getValue(key, value)
}
