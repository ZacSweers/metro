// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.fir

import com.intellij.psi.PsiElement
import dev.zacsweers.metro.compiler.compat.DiagnosticPosition
import dev.zacsweers.metro.compiler.compat.DiagnosticPosition.DEFAULT
import org.jetbrains.kotlin.AbstractKtSourceElement
import org.jetbrains.kotlin.diagnostics.DiagnosticContext
import org.jetbrains.kotlin.diagnostics.DiagnosticReporter
import org.jetbrains.kotlin.diagnostics.KtDiagnosticFactory0
import org.jetbrains.kotlin.diagnostics.KtDiagnosticFactory1
import org.jetbrains.kotlin.diagnostics.KtDiagnosticFactory2
import org.jetbrains.kotlin.diagnostics.KtDiagnosticsContainer
import org.jetbrains.kotlin.diagnostics.Severity.ERROR
import org.jetbrains.kotlin.diagnostics.Severity.WARNING

internal inline fun <reified P : PsiElement> KtDiagnosticsContainer.error0Compat(
  positioningStrategy: DiagnosticPosition = DEFAULT,
) =
  with(firCompatContext) {
    diagnosticFactory0Compat(ERROR, positioningStrategy, P::class)
  }

internal inline fun <reified P : PsiElement, A> KtDiagnosticsContainer.error1Compat(
  positioningStrategy: DiagnosticPosition = DEFAULT,
) =
  with(firCompatContext) {
    diagnosticFactory1Compat<A>(ERROR, positioningStrategy, P::class)
  }

internal inline fun <reified P : PsiElement, A, B> KtDiagnosticsContainer.error2Compat(
  positioningStrategy: DiagnosticPosition = DEFAULT,
) =
  with(firCompatContext) {
    diagnosticFactory2Compat<A, B>(ERROR, positioningStrategy, P::class)
  }

internal inline fun <reified P : PsiElement> KtDiagnosticsContainer.warning0Compat(
  positioningStrategy: DiagnosticPosition = DEFAULT,
) =
  with(firCompatContext) {
    diagnosticFactory0Compat(WARNING, positioningStrategy, P::class)
  }

internal inline fun <reified P : PsiElement, A> KtDiagnosticsContainer.warning1Compat(
  positioningStrategy: DiagnosticPosition = DEFAULT,
) =
  with(firCompatContext) {
    diagnosticFactory1Compat<A>(WARNING, positioningStrategy, P::class)
  }

// Import these in place of Kotlin's `reportOn`. Kotlin's overloads have an optional positioning
// parameter whose type changed in 2.5.20, so a direct call only links on one side of that change.
context(_: DiagnosticContext)
internal fun DiagnosticReporter.reportOn(
  element: AbstractKtSourceElement?,
  factory: KtDiagnosticFactory0,
) {
  with(firCompatContext) { reportOnCompat(element, factory) }
}

context(_: DiagnosticContext)
internal fun <A : Any> DiagnosticReporter.reportOn(
  element: AbstractKtSourceElement?,
  factory: KtDiagnosticFactory1<A>,
  a: A,
) {
  with(firCompatContext) { reportOnCompat(element, factory, a) }
}

context(_: DiagnosticContext)
internal fun <A : Any, B : Any> DiagnosticReporter.reportOn(
  element: AbstractKtSourceElement?,
  factory: KtDiagnosticFactory2<A, B>,
  a: A,
  b: B,
) {
  with(firCompatContext) { reportOnCompat(element, factory, a, b) }
}
