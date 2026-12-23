// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.fir.checkers

import dev.zacsweers.metro.compiler.metroAnnotations
import org.jetbrains.kotlin.fir.FirElement
import org.jetbrains.kotlin.fir.analysis.checkers.context.CheckerContext
import org.jetbrains.kotlin.fir.expressions.FirQualifiedAccessExpression
import org.jetbrains.kotlin.fir.expressions.toResolvedCallableSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirValueParameterSymbol
import org.jetbrains.kotlin.fir.visitors.FirVisitorVoid

/**
 * Kotlin evaluates defaults before the generated function reads its providers. Reading a provider
 * again could supply a different instance. Match symbols so nested captures count and local
 * parameters with the same name remain valid.
 */
context(context: CheckerContext)
internal fun FirValueParameterSymbol.injectedDefaultReference(): FirValueParameterSymbol? {
  if (!hasDefaultValue) {
    return null
  }

  val default = resolvedDefaultValue ?: return null
  val owner = containingDeclarationSymbol
  var captured: FirValueParameterSymbol? = null
  default.accept(
    object : FirVisitorVoid() {
      override fun visitElement(element: FirElement) {
        if (captured != null) {
          return
        }

        val symbol = (element as? FirQualifiedAccessExpression)?.toResolvedCallableSymbol()
        val isParameter =
          symbol is FirValueParameterSymbol && symbol.containingDeclarationSymbol == owner
        if (isParameter && !symbol.metroAnnotations().isAssisted) {
          captured = symbol
          return
        }

        element.acceptChildren(this)
      }
    },
  )

  return captured
}
