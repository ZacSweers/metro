// Copyright (C) 2024 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.fir

import dev.zacsweers.metro.compiler.graph.identity.TypeKeyIdentity
import dev.zacsweers.metro.compiler.graph.identity.typeIdentity
import dev.zacsweers.metro.compiler.memoize
import org.jetbrains.kotlin.descriptors.annotations.AnnotationUseSiteTarget
import org.jetbrains.kotlin.fir.FirSession
import org.jetbrains.kotlin.fir.declarations.FirCallableDeclaration
import org.jetbrains.kotlin.fir.declarations.FirFunction
import org.jetbrains.kotlin.fir.declarations.FirProperty
import org.jetbrains.kotlin.fir.declarations.FirReceiverParameter
import org.jetbrains.kotlin.fir.declarations.FirValueParameter
import org.jetbrains.kotlin.fir.expressions.FirAnnotation
import org.jetbrains.kotlin.fir.resolve.substitution.ConeSubstitutor
import org.jetbrains.kotlin.fir.symbols.impl.FirValueParameterSymbol
import org.jetbrains.kotlin.fir.types.ConeKotlinType
import org.jetbrains.kotlin.fir.types.FirTypeRef
import org.jetbrains.kotlin.fir.types.coneType

internal class FirTypeKey(
  session: FirSession,
  val type: ConeKotlinType,
  val qualifier: MetroFirAnnotation? = null,
) : Comparable<FirTypeKey> {
  private val cachedHashCode: Int = (type.hashCode() * 31) + (qualifier?.hashCode() ?: 0)
  private val typeReader = session.metroFirBuiltIns.typeReader
  val identity: TypeKeyIdentity by memoize {
    TypeKeyIdentity(typeReader.typeIdentity(type), qualifier?.identity)
  }
  private val cachedToString by memoize {
    render(short = false, includeAbbreviation = true, includeQualifier = true)
  }

  override fun toString(): String = cachedToString

  override fun hashCode(): Int = cachedHashCode

  override fun equals(other: Any?): Boolean {
    if (this === other) return true
    if (other !is FirTypeKey) return false
    if (cachedHashCode != other.cachedHashCode) return false
    return type == other.type && qualifier == other.qualifier
  }

  override fun compareTo(other: FirTypeKey): Int {
    if (this == other) return 0
    return identity.compareTo(other.identity)
  }

  fun render(
    short: Boolean,
    includeAbbreviation: Boolean = !short,
    includeQualifier: Boolean = true,
  ): String = buildString {
    if (includeQualifier) {
      qualifier?.let {
        append(it.simpleString())
        append(" ")
      }
    }
    renderType(short, type, includeAbbreviation)
  }

  companion object {
    fun from(
      session: FirSession,
      property: FirProperty,
      substitutor: ConeSubstitutor = ConeSubstitutor.Empty,
    ): FirTypeKey {
      return from(session, property.returnTypeRef, property.annotations, substitutor)
    }

    fun from(
      session: FirSession,
      parameter: FirValueParameter,
      substitutor: ConeSubstitutor = ConeSubstitutor.Empty,
    ): FirTypeKey {
      return from(session, parameter.symbol, substitutor)
    }

    fun from(
      session: FirSession,
      parameter: FirValueParameterSymbol,
      substitutor: ConeSubstitutor = ConeSubstitutor.Empty,
    ): FirTypeKey {
      val annotations = parameter.resolvedCompilerAnnotationsWithClassIds
      return from(session, parameter.resolvedReturnTypeRef, annotations, substitutor)
    }

    fun from(
      session: FirSession,
      parameter: FirReceiverParameter,
      target: FirCallableDeclaration,
      substitutor: ConeSubstitutor = ConeSubstitutor.Empty,
    ): FirTypeKey {
      val receiverAnnotations =
        parameter.annotations +
          target.annotations.filter { it.useSiteTarget == AnnotationUseSiteTarget.RECEIVER }
      return from(session, parameter.typeRef, receiverAnnotations, substitutor)
    }

    fun from(
      session: FirSession,
      function: FirFunction,
      substitutor: ConeSubstitutor = ConeSubstitutor.Empty,
    ): FirTypeKey {
      return from(session, function.returnTypeRef, function.annotations, substitutor)
    }

    fun from(
      session: FirSession,
      typeRef: FirTypeRef,
      annotations: List<FirAnnotation>,
      substitutor: ConeSubstitutor = ConeSubstitutor.Empty,
    ): FirTypeKey {
      val qualifier = annotations.qualifierAnnotation(session)
      return FirTypeKey(session, substitutor.substituteOrSelf(typeRef.coneType), qualifier)
    }

    fun from(
      session: FirSession,
      coneType: ConeKotlinType,
      annotations: List<FirAnnotation>,
    ): FirTypeKey {
      val qualifier = annotations.qualifierAnnotation(session)
      return FirTypeKey(session, coneType, qualifier)
    }
  }
}
