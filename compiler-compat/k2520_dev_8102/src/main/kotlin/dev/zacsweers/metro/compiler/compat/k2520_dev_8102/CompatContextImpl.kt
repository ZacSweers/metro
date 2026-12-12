// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.compat.k2520_dev_8102

import dev.zacsweers.metro.compiler.compat.CompatContext
import dev.zacsweers.metro.compiler.compat.k2520_dev_7612.CompatContextImpl as DelegateType
import org.jetbrains.kotlin.GeneratedDeclarationKey
import org.jetbrains.kotlin.fir.FirSession
import org.jetbrains.kotlin.fir.declarations.FirDeclarationOrigin
import org.jetbrains.kotlin.fir.extensions.CompanionObjectGenerationContext
import org.jetbrains.kotlin.fir.extensions.FirDeclarationGenerationExtension
import org.jetbrains.kotlin.fir.symbols.impl.FirRegularClassSymbol

/** Requests shared companions for source graphs on Kotlin 2.5.20-dev-8102 and later. */
public class CompatContextImpl : CompatContext by DelegateType() {
  override val supportsSharedCompanions: Boolean = true

  override fun sharedCompanionGenerator(
    key: GeneratedDeclarationKey,
    needsCompanion: (FirSession, FirRegularClassSymbol) -> Boolean,
  ): FirDeclarationGenerationExtension.Factory {
    return FirDeclarationGenerationExtension.Factory { session ->
      object : FirDeclarationGenerationExtension(session) {
        override fun needsCompanionObject(
          classSymbol: FirRegularClassSymbol,
          context: CompanionObjectGenerationContext,
        ): GeneratedDeclarationKey? {
          return if (needsCompanion(session, classSymbol)) {
            key
          } else {
            null
          }
        }
      }
    }
  }

  override val FirDeclarationOrigin.sharedCompanionKeys: Set<GeneratedDeclarationKey>
    get() = (this as? FirDeclarationOrigin.Plugin.SharedCompanion)?.keys.orEmpty()

  public class Factory : CompatContext.Factory {
    override val minVersion: String = "2.5.20-dev-8102"

    override fun create(): CompatContext = CompatContextImpl()
  }
}
