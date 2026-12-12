// Copyright (C) 2025 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.fir.generators

import dev.zacsweers.metro.compiler.compat.FirSupertypeGenerator
import org.jetbrains.kotlin.fir.declarations.FirClassLikeDeclaration
import org.jetbrains.kotlin.fir.declarations.FirDeclarationOrigin

/**
 * FIR extensions run on Java sources too (!!), so we decorate ours with this to only operate on
 * Kotlin sources.
 */
internal class KotlinOnlyFirSupertypeGenerationExtension(
  private val delegate: FirSupertypeGenerator,
) : FirSupertypeGenerator by delegate {
  override fun needTransformSupertypes(declaration: FirClassLikeDeclaration): Boolean {
    return if (declaration.symbol.origin is FirDeclarationOrigin.Java.Source) {
      false
    } else {
      delegate.needTransformSupertypes(declaration)
    }
  }
}

internal fun FirSupertypeGenerator.kotlinOnly() = KotlinOnlyFirSupertypeGenerationExtension(this)
