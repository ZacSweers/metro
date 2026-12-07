// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.fir

import com.intellij.psi.PsiElement
import dev.zacsweers.metro.compiler.compat.CompatContext
import org.jetbrains.kotlin.diagnostics.AbstractSourceElementPositioningStrategy
import org.jetbrains.kotlin.diagnostics.DiagnosticFactory0DelegateProvider
import org.jetbrains.kotlin.diagnostics.DiagnosticFactory1DelegateProvider
import org.jetbrains.kotlin.diagnostics.DiagnosticFactory2DelegateProvider
import org.jetbrains.kotlin.diagnostics.KtDiagnosticsContainer
import org.jetbrains.kotlin.diagnostics.Severity.ERROR
import org.jetbrains.kotlin.diagnostics.Severity.WARNING
import org.jetbrains.kotlin.diagnostics.SourceElementPositioningStrategies.DEFAULT

private val diagnosticFactoryCompatContext by lazy { CompatContext.create() }

internal inline fun <reified P : PsiElement> KtDiagnosticsContainer.error0Compat(
  positioningStrategy: AbstractSourceElementPositioningStrategy = DEFAULT,
) =
  with(diagnosticFactoryCompatContext) {
    DiagnosticFactory0DelegateProvider(ERROR, positioningStrategy, this@error0Compat)
  }

internal inline fun <reified P : PsiElement, A> KtDiagnosticsContainer.error1Compat(
  positioningStrategy: AbstractSourceElementPositioningStrategy = DEFAULT,
) =
  with(diagnosticFactoryCompatContext) {
    DiagnosticFactory1DelegateProvider<A>(ERROR, positioningStrategy, this@error1Compat)
  }

internal inline fun <reified P : PsiElement, A, B> KtDiagnosticsContainer.error2Compat(
  positioningStrategy: AbstractSourceElementPositioningStrategy = DEFAULT,
) =
  with(diagnosticFactoryCompatContext) {
    DiagnosticFactory2DelegateProvider<A, B>(ERROR, positioningStrategy, this@error2Compat)
  }

internal inline fun <reified P : PsiElement> KtDiagnosticsContainer.warning0Compat(
  positioningStrategy: AbstractSourceElementPositioningStrategy = DEFAULT,
) =
  with(diagnosticFactoryCompatContext) {
    DiagnosticFactory0DelegateProvider(WARNING, positioningStrategy, this@warning0Compat)
  }

internal inline fun <reified P : PsiElement, A> KtDiagnosticsContainer.warning1Compat(
  positioningStrategy: AbstractSourceElementPositioningStrategy = DEFAULT,
) =
  with(diagnosticFactoryCompatContext) {
    DiagnosticFactory1DelegateProvider<A>(WARNING, positioningStrategy, this@warning1Compat)
  }
