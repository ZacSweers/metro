// Copyright (C) 2025 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.fir.generators

import dev.zacsweers.metro.compiler.compat.FirSupertypeGenerator
import org.jetbrains.kotlin.fir.declarations.FirClassLikeDeclaration
import org.jetbrains.kotlin.fir.declarations.FirDeclarationOrigin
import org.jetbrains.kotlin.fir.declarations.FirRegularClass
import org.jetbrains.kotlin.fir.extensions.FirDeclarationPredicateRegistrar
import org.jetbrains.kotlin.fir.extensions.PluginTypeResolver
import org.jetbrains.kotlin.fir.types.ConeKotlinType
import org.jetbrains.kotlin.fir.types.FirResolvedTypeRef

internal abstract class DelegatingFirSupertypeGenerator(
  protected val delegate: FirSupertypeGenerator,
) : FirSupertypeGenerator(delegate.session) {
  override fun needsGeneratedClassBridge(klass: FirRegularClass): Boolean =
    delegate.needsGeneratedClassBridge(klass)

  override fun computeAdditionalSupertypes(
    classLikeDeclaration: FirClassLikeDeclaration,
    resolvedSupertypes: List<FirResolvedTypeRef>,
    typeResolver: PluginTypeResolver,
  ): List<ConeKotlinType> =
    delegate.computeAdditionalSupertypes(classLikeDeclaration, resolvedSupertypes, typeResolver)

  override fun needTransformSupertypes(declaration: FirClassLikeDeclaration): Boolean =
    delegate.needTransformSupertypes(declaration)

  override fun FirDeclarationPredicateRegistrar.registerPredicates() =
    with(delegate) { registerPredicates() }
}

/**
 * FIR extensions run on Java sources too (!!), so we decorate ours with this to only operate on
 * Kotlin sources.
 */
internal class KotlinOnlyFirSupertypeGenerationExtension(delegate: FirSupertypeGenerator) :
  DelegatingFirSupertypeGenerator(delegate) {
  override fun needTransformSupertypes(declaration: FirClassLikeDeclaration): Boolean {
    return if (declaration.symbol.origin is FirDeclarationOrigin.Java.Source) {
      false
    } else {
      delegate.needTransformSupertypes(declaration)
    }
  }
}

internal fun FirSupertypeGenerator.kotlinOnly() = KotlinOnlyFirSupertypeGenerationExtension(this)
