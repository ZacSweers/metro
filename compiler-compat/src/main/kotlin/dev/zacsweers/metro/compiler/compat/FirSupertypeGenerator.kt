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

public interface FirSupertypeGenerator {
  public fun FirDeclarationPredicateRegistrar.registerPredicates()

  public fun needTransformSupertypes(declaration: FirClassLikeDeclaration): Boolean

  /** Other plugins can create nested classes outside Metro's declaration generator. */
  public fun needsGeneratedClassBridge(klass: FirRegularClass): Boolean = false

  public fun computeAdditionalSupertypes(
    classLikeDeclaration: FirClassLikeDeclaration,
    resolvedSupertypes: List<FirResolvedTypeRef>,
    typeResolver: CompatTypeResolver?,
  ): List<ConeKotlinType>
}
