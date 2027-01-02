// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.fir

import org.jetbrains.kotlin.fir.backend.FirMetadataSource
import org.jetbrains.kotlin.fir.declarations.DirectDeclarationsAccess
import org.jetbrains.kotlin.fir.declarations.FirCallableDeclaration
import org.jetbrains.kotlin.fir.declarations.FirClass
import org.jetbrains.kotlin.fir.declarations.FirDeclarationDataKey
import org.jetbrains.kotlin.fir.declarations.FirDeclarationDataRegistry
import org.jetbrains.kotlin.fir.symbols.SymbolInternals
import org.jetbrains.kotlin.fir.symbols.impl.FirClassSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirNamedFunctionSymbol
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.declarations.IrSimpleFunction

/** FIR declaration attributes used by Metro to tag generated declarations with metadata. */
internal object MetroFirAttributes {
  /**
   * Marks a class returned by a
   * [MetroFirDeclarationGenerationExtension][dev.zacsweers.metro.compiler.api.fir.MetroFirDeclarationGenerationExtension].
   *
   * This is used to prevent contribution provider generation for these classes, since FIR cannot
   * generate top-level classes from other generated top-level classes.
   */
  object IsExtensionGenerated : FirDeclarationDataKey()

  /**
   * Marks a callable an extension attached directly to a generated class. Kotlin can omit these
   * members from metadata, so Metro publishes their bindings through a mirror.
   */
  object IsAttachedExtensionMember : FirDeclarationDataKey()

  /** The exact top-level function represented by a generated injectable class. */
  object InjectedFunctionSource : FirDeclarationDataKey()
}

internal var FirClass.isExtensionGenerated: Boolean? by
  FirDeclarationDataRegistry.data(MetroFirAttributes.IsExtensionGenerated)
  private set

/** Tags the class and its initial members before Kotlin invokes the callable generators. */
@OptIn(DirectDeclarationsAccess::class)
internal fun FirClass.markAsExtensionGenerated() {
  isExtensionGenerated = true

  for (member in declarations) {
    if (member is FirCallableDeclaration) {
      member.isAttachedExtensionMember = true
    }
  }
}

internal var FirCallableDeclaration.isAttachedExtensionMember: Boolean? by
  FirDeclarationDataRegistry.data(MetroFirAttributes.IsAttachedExtensionMember)
  private set

internal val IrSimpleFunction.isAttachedExtensionMember: Boolean
  get() {
    val source = correspondingPropertySymbol?.owner?.metadata ?: metadata
    val member = (source as? FirMetadataSource)?.fir as? FirCallableDeclaration
    return member?.isAttachedExtensionMember == true
  }

internal val IrClass.isExtensionGenerated: Boolean
  get() = (metadata as? FirMetadataSource.Class)?.fir?.isExtensionGenerated == true

internal var FirClass.injectedFunctionSource: FirNamedFunctionSymbol? by
  FirDeclarationDataRegistry.data(MetroFirAttributes.InjectedFunctionSource)

@OptIn(SymbolInternals::class)
internal val FirClassSymbol<*>.injectedFunctionSource: FirNamedFunctionSymbol?
  get() = fir.injectedFunctionSource

internal val IrClass.injectedFunctionSource: FirNamedFunctionSymbol?
  get() = (metadata as? FirMetadataSource.Class)?.fir?.injectedFunctionSource
