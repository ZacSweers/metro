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

// These helpers build Kotlin diagnostic factories with the adapter chosen for this compilation.
// Call them on that adapter from a property initializer in a KtDiagnosticsContainer, like
// `val MY_ERROR by compat.error1<KtElement, String>()`. The enclosing container fills the context
// parameter.

context(container: KtDiagnosticsContainer)
internal inline fun <reified P : PsiElement> CompatContext.error0Compat(
  positioningStrategy: AbstractSourceElementPositioningStrategy = DEFAULT,
) = container.diagnosticFactory0Compat(ERROR, positioningStrategy, P::class)

context(container: KtDiagnosticsContainer)
internal inline fun <reified P : PsiElement, A> CompatContext.error1Compat(
  positioningStrategy: AbstractSourceElementPositioningStrategy = DEFAULT,
) = container.diagnosticFactory1Compat<A>(ERROR, positioningStrategy, P::class)

context(container: KtDiagnosticsContainer)
internal inline fun <reified P : PsiElement, A, B> CompatContext.error2Compat(
  positioningStrategy: AbstractSourceElementPositioningStrategy = DEFAULT,
) = container.diagnosticFactory2Compat<A, B>(ERROR, positioningStrategy, P::class)

context(container: KtDiagnosticsContainer)
internal inline fun <reified P : PsiElement> CompatContext.warning0Compat(
  positioningStrategy: AbstractSourceElementPositioningStrategy = DEFAULT,
) = container.diagnosticFactory0Compat(WARNING, positioningStrategy, P::class)

context(container: KtDiagnosticsContainer)
internal inline fun <reified P : PsiElement, A> CompatContext.warning1Compat(
  positioningStrategy: AbstractSourceElementPositioningStrategy = DEFAULT,
) = container.diagnosticFactory1Compat<A>(WARNING, positioningStrategy, P::class)
