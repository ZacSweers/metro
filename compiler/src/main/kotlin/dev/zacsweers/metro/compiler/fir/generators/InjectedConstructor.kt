// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.fir.generators

import dev.zacsweers.metro.compiler.fir.MetroFirValueParameter
import dev.zacsweers.metro.compiler.mapNotNullToSet
import org.jetbrains.kotlin.fir.backend.FirMetadataSource
import org.jetbrains.kotlin.fir.declarations.FirClass
import org.jetbrains.kotlin.fir.declarations.FirDeclarationDataKey
import org.jetbrains.kotlin.fir.declarations.FirDeclarationDataRegistry
import org.jetbrains.kotlin.fir.symbols.impl.FirConstructorSymbol
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.declarations.IrConstructor
import org.jetbrains.kotlin.ir.util.parentAsClass
import org.jetbrains.kotlin.name.Name

/** The constructor FIR selected for injection can be a secondary constructor. */
internal class InjectedConstructor(
  private val symbol: FirConstructorSymbol,
  val isAssistedInject: Boolean,
  parameters: List<MetroFirValueParameter>,
) {
  val assistedParameters: Set<Name> =
    if (isAssistedInject) {
      parameters.mapNotNullToSet { parameter -> parameter.name.takeIf { parameter.isAssisted } }
    } else {
      emptySet()
    }

  fun matches(constructor: IrConstructor): Boolean =
    (constructor.metadata as? FirMetadataSource.Function)?.fir?.symbol === symbol

  object Attribute : FirDeclarationDataKey()
}

internal var FirClass.injectedConstructor: InjectedConstructor? by
  FirDeclarationDataRegistry.data(InjectedConstructor.Attribute)

internal val IrClass.firInjectedConstructor: InjectedConstructor?
  get() = (metadata as? FirMetadataSource.Class)?.fir?.injectedConstructor

internal val IrConstructor.firInjectedConstructor: InjectedConstructor?
  get() = parentAsClass.firInjectedConstructor?.takeIf { it.matches(this) }
