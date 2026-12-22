// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.circuit

import dev.zacsweers.metro.compiler.api.GraphContribution
import dev.zacsweers.metro.compiler.api.fir.FirContributionProvider
import dev.zacsweers.metro.compiler.fir.MetroFirTypeResolver
import dev.zacsweers.metro.compiler.fir.allSessions
import dev.zacsweers.metro.compiler.fir.annotationsIn
import dev.zacsweers.metro.compiler.fir.cliCached
import dev.zacsweers.metro.compiler.fir.metroFirCaches
import org.jetbrains.kotlin.fir.FirSession
import org.jetbrains.kotlin.fir.extensions.FirDeclarationPredicateRegistrar
import org.jetbrains.kotlin.fir.symbols.impl.FirRegularClassSymbol
import org.jetbrains.kotlin.name.ClassId

/** Provides Circuit serializer registration metadata to Metro's graph merging. */
public class CircuitSerializableContributionExtension(private val session: FirSession) :
  FirContributionProvider {

  private val annotatedSerializableClasses by session.cliCached {
    session.allSessions.flatMap { it.findCircuitSerializableClasses() }
  }

  override fun FirDeclarationPredicateRegistrar.registerPredicates() {
    session.circuitFirSymbols?.let { register(it.serializablePredicate) }
  }

  override fun getContributions(
    scopeClassId: ClassId,
  ): List<GraphContribution> {
    val typeResolverFactory = session.metroFirCaches.typeResolverFactory
    return annotatedSerializableClasses.mapNotNull { serializedType ->
      val typeResolver = typeResolverFactory.create(serializedType) ?: return@mapNotNull null
      computeContribution(serializedType, scopeClassId, typeResolver)
    }
  }

  private fun computeContribution(
    serializedType: FirRegularClassSymbol,
    requestedScopeClassId: ClassId,
    typeResolver: MetroFirTypeResolver,
  ): GraphContribution? {
    val annotation =
      serializedType
        .annotationsIn(session, setOf(CircuitClassIds.CircuitSerializable))
        .firstOrNull() ?: return null
    val scopeClassId =
      annotation.extractCircuitScopeClassId(session, typeResolver, argumentIndex = 0) ?: return null
    if (scopeClassId != requestedScopeClassId) {
      return null
    }

    val registrationClassId = serializedType.classId.circuitSerializerRegistrationClassId()
    return GraphContribution.GeneratedMarker(registrationClassId, scopeClassId)
  }
}
