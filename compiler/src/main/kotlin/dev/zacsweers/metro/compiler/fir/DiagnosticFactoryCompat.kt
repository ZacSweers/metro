// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.fir

import com.intellij.psi.PsiElement
import dev.zacsweers.metro.compiler.compat.CompatContext
import org.jetbrains.kotlin.diagnostics.AbstractSourceElementPositioningStrategy
import org.jetbrains.kotlin.diagnostics.KtDiagnosticsContainer
import org.jetbrains.kotlin.diagnostics.Severity.ERROR
import org.jetbrains.kotlin.diagnostics.Severity.WARNING
import org.jetbrains.kotlin.diagnostics.SourceElementPositioningStrategies.DEFAULT

/** Builds Kotlin diagnostic factories with the adapter chosen for this compilation. */
internal abstract class DiagnosticFactoryCompat(
  private val compatContext: CompatContext,
) : KtDiagnosticsContainer() {
  protected inline fun <reified P : PsiElement> error0(
    positioningStrategy: AbstractSourceElementPositioningStrategy = DEFAULT,
  ) =
    with(compatContext) {
      diagnosticFactory0Compat(ERROR, positioningStrategy, P::class)
    }

  protected inline fun <reified P : PsiElement, A> error1(
    positioningStrategy: AbstractSourceElementPositioningStrategy = DEFAULT,
  ) =
    with(compatContext) {
      diagnosticFactory1Compat<A>(ERROR, positioningStrategy, P::class)
    }

  protected inline fun <reified P : PsiElement, A, B> error2(
    positioningStrategy: AbstractSourceElementPositioningStrategy = DEFAULT,
  ) =
    with(compatContext) {
      diagnosticFactory2Compat<A, B>(ERROR, positioningStrategy, P::class)
    }

  protected inline fun <reified P : PsiElement> warning0(
    positioningStrategy: AbstractSourceElementPositioningStrategy = DEFAULT,
  ) =
    with(compatContext) {
      diagnosticFactory0Compat(WARNING, positioningStrategy, P::class)
    }

  protected inline fun <reified P : PsiElement, A> warning1(
    positioningStrategy: AbstractSourceElementPositioningStrategy = DEFAULT,
  ) =
    with(compatContext) {
      diagnosticFactory1Compat<A>(WARNING, positioningStrategy, P::class)
    }
}
