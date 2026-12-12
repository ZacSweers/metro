// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.fir

import com.intellij.psi.PsiElement
import dev.zacsweers.metro.compiler.compat.DiagnosticPosition
import dev.zacsweers.metro.compiler.compat.DiagnosticPosition.DEFAULT
import org.jetbrains.kotlin.AbstractKtSourceElement
import dev.zacsweers.metro.compiler.compat.CompatContext
import org.jetbrains.kotlin.fir.analysis.checkers.context.CheckerContext
import org.jetbrains.kotlin.diagnostics.DiagnosticReporter
import org.jetbrains.kotlin.diagnostics.KtDiagnosticFactory0
import org.jetbrains.kotlin.diagnostics.KtDiagnosticFactory1
import org.jetbrains.kotlin.diagnostics.KtDiagnosticFactory2
import org.jetbrains.kotlin.diagnostics.KtDiagnosticsContainer
import org.jetbrains.kotlin.diagnostics.Severity.ERROR
import org.jetbrains.kotlin.diagnostics.Severity.WARNING


// These helpers build Kotlin diagnostic factories with the adapter chosen for this compilation.
// Call them on that adapter from a property initializer in a KtDiagnosticsContainer, like
// `val MY_ERROR by compat.error1<KtElement, String>()`. The enclosing container fills the context
// parameter.

context(container: KtDiagnosticsContainer)
internal inline fun <reified P : PsiElement> CompatContext.error0Compat(
  positioningStrategy: DiagnosticPosition = DEFAULT,
) = container.diagnosticFactory0Compat(ERROR, positioningStrategy, P::class)

context(container: KtDiagnosticsContainer)
internal inline fun <reified P : PsiElement, A> CompatContext.error1Compat(
  positioningStrategy: DiagnosticPosition = DEFAULT,
) = container.diagnosticFactory1Compat<A>(ERROR, positioningStrategy, P::class)

context(container: KtDiagnosticsContainer)
internal inline fun <reified P : PsiElement, A, B> CompatContext.error2Compat(
  positioningStrategy: DiagnosticPosition = DEFAULT,
) = container.diagnosticFactory2Compat<A, B>(ERROR, positioningStrategy, P::class)

context(container: KtDiagnosticsContainer)
internal inline fun <reified P : PsiElement> CompatContext.warning0Compat(
  positioningStrategy: DiagnosticPosition = DEFAULT,
) = container.diagnosticFactory0Compat(WARNING, positioningStrategy, P::class)

context(container: KtDiagnosticsContainer)
internal inline fun <reified P : PsiElement, A> CompatContext.warning1Compat(
  positioningStrategy: DiagnosticPosition = DEFAULT,
) = container.diagnosticFactory1Compat<A>(WARNING, positioningStrategy, P::class)

// Import these in place of Kotlin's `reportOn`. Kotlin's overloads have an optional positioning
// parameter whose type changed in 2.5.20, so a direct call only links on one side of that change.
context(context: CheckerContext)
internal fun DiagnosticReporter.reportOn(
  element: AbstractKtSourceElement?,
  factory: KtDiagnosticFactory0,
) {
  with(context.session.compatContext) { reportOnCompat(element, factory) }
}

context(context: CheckerContext)
internal fun <A : Any> DiagnosticReporter.reportOn(
  element: AbstractKtSourceElement?,
  factory: KtDiagnosticFactory1<A>,
  a: A,
) {
  with(context.session.compatContext) { reportOnCompat(element, factory, a) }
}

context(context: CheckerContext)
internal fun <A : Any, B : Any> DiagnosticReporter.reportOn(
  element: AbstractKtSourceElement?,
  factory: KtDiagnosticFactory2<A, B>,
  a: A,
  b: B,
) {
  with(context.session.compatContext) { reportOnCompat(element, factory, a, b) }
}
