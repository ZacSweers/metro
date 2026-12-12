// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.compat

import org.jetbrains.kotlin.fir.declarations.FirClassLikeDeclaration
import org.jetbrains.kotlin.fir.declarations.FirRegularClass
import org.jetbrains.kotlin.fir.extensions.FirDeclarationPredicateRegistrar
import org.jetbrains.kotlin.fir.types.ConeKotlinType
import org.jetbrains.kotlin.fir.types.FirResolvedTypeRef
import org.jetbrains.kotlin.fir.types.FirUserTypeRef

/** Resolves user types in the current generation callback's owner scope. */
public fun interface CompatTypeResolver {
  public fun resolveUserType(type: FirUserTypeRef): FirResolvedTypeRef
}

/**
 * A supertype generator that's independent of the Kotlin version. Kotlin's
 * `FirSupertypeGenerationExtension` callbacks take different resolver types across versions, so
 * [CompatContext.createSupertypeGenerationExtension] adapts this interface to the running one.
 */
public interface FirSupertypeGenerator {
  public fun FirDeclarationPredicateRegistrar.registerPredicates()

  public fun needTransformSupertypes(declaration: FirClassLikeDeclaration): Boolean

  /**
   * Returns true if [klass] needs supertypes from Kotlin's
   * `computeAdditionalSupertypesForGeneratedNestedClass` callback. Other plugins can create nested
   * classes outside Metro's declaration generators, so Metro can't add supertypes when it creates
   * them.
   */
  public fun needsGeneratedClassBridge(klass: FirRegularClass): Boolean = false

  public fun computeAdditionalSupertypes(
    classLikeDeclaration: FirClassLikeDeclaration,
    resolvedSupertypes: List<FirResolvedTypeRef>,
    typeResolver: CompatTypeResolver?,
  ): List<ConeKotlinType>
}
