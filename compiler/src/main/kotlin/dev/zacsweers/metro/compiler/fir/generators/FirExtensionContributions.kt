// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.fir.generators

import dev.zacsweers.metro.compiler.ExtensionSupertypes
import dev.zacsweers.metro.compiler.api.GraphContribution
import dev.zacsweers.metro.compiler.boundError
import dev.zacsweers.metro.compiler.fir.metroFirBuiltIns
import dev.zacsweers.metro.compiler.fir.render
import dev.zacsweers.metro.compiler.fir.substitutor
import dev.zacsweers.metro.compiler.graph.identity.TypeIdentity
import dev.zacsweers.metro.compiler.graph.identity.typeIdentity
import org.jetbrains.kotlin.fir.FirSession
import org.jetbrains.kotlin.fir.resolve.toRegularClassSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirClassLikeSymbol
import org.jetbrains.kotlin.fir.types.ConeKotlinType
import org.jetbrains.kotlin.fir.types.coneType
import org.jetbrains.kotlin.fir.types.constructClassLikeType
import org.jetbrains.kotlin.fir.types.constructType
import org.jetbrains.kotlin.fir.types.isSubtypeOf
import org.jetbrains.kotlin.fir.types.type
import org.jetbrains.kotlin.fir.types.typeContext
import org.jetbrains.kotlin.fir.types.withNullability
import org.jetbrains.kotlin.name.ClassId

internal class FirExtensionContributions(
  private val session: FirSession,
  private val graph: FirClassLikeSymbol<*>,
  private val onError: (String) -> Unit,
) : ExtensionSupertypes<ConeKotlinType>() {
  override fun report(message: String) = onError(message)

  override fun describe(type: ConeKotlinType): String = type.render(short = false)

  override fun identity(type: ConeKotlinType): TypeIdentity =
    session.metroFirBuiltIns.typeReader.typeIdentity(type)

  override val parameterCount: Int
    get() = graph.typeParameterSymbols.size

  override fun parameter(index: Int): ConeKotlinType? =
    graph.typeParameterSymbols.getOrNull(index)?.constructType()

  override fun nullable(type: ConeKotlinType): ConeKotlinType =
    type.withNullability(nullable = true, session.typeContext)

  override fun classType(
    classId: ClassId,
    arguments: List<ConeKotlinType>,
    source: GraphContribution,
  ): ConeKotlinType? {
    val type = classId.constructClassLikeType(arguments.toTypedArray())
    // An extension can reference a generated contribution marker before its symbol exists.
    if (source is GraphContribution.GeneratedMarker) {
      return type
    }

    val symbol =
      checkClass(source, classId, type.toRegularClassSymbol(session)) { it.classKind }
        ?: return null
    return type.takeIf {
      validArity(source, classId, symbol.typeParameterSymbols.size, arguments.size)
    }
  }
}

/** Source bounds aren't resolved during supertype generation. Check them with the graph. */
internal class ContributedSupertype(
  private val source: GraphContribution,
  private val type: ConeKotlinType,
) {
  fun error(session: FirSession): String? = checkBounds(type, session)

  private fun checkBounds(type: ConeKotlinType, session: FirSession): String? {
    if (type.typeArguments.isEmpty()) {
      return null
    }

    val symbol = type.toRegularClassSymbol(session) ?: return null
    val arguments = type.typeArguments.map { it.type ?: return null }
    val substitution = substitutor(symbol, arguments, session)
    for ((index, parameter = value) in symbol.typeParameterSymbols.withIndex()) {
      val argument = arguments[index]
      for (bound in parameter.resolvedBounds) {
        val expected = substitution.substituteOrSelf(bound.coneType)
        if (!argument.isSubtypeOf(expected, session)) {
          return source.boundError(argument.render(short = false), expected.render(short = false))
        }
      }

      checkBounds(argument, session)?.let {
        return it
      }
    }

    return null
  }
}
