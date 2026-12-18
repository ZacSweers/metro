// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.fir

import org.jetbrains.kotlin.diagnostics.AbstractSourceElementPositioningStrategy
import org.jetbrains.kotlin.diagnostics.DiagnosticFactory0DelegateProvider
import org.jetbrains.kotlin.diagnostics.DiagnosticFactory1DelegateProvider
import org.jetbrains.kotlin.diagnostics.DiagnosticFactory2DelegateProvider
import org.jetbrains.kotlin.diagnostics.KtDiagnosticsContainer
import org.jetbrains.kotlin.diagnostics.PositioningStrategyKinds
import org.jetbrains.kotlin.diagnostics.Severity.ERROR
import org.jetbrains.kotlin.diagnostics.Severity.WARNING

private val DEFAULT = PositioningStrategyKinds.DEFAULT

internal fun KtDiagnosticsContainer.error0Compat(
  positioningStrategy: AbstractSourceElementPositioningStrategy = DEFAULT,
) = DiagnosticFactory0DelegateProvider(ERROR, positioningStrategy, this)

internal fun <A> KtDiagnosticsContainer.error1Compat(
  positioningStrategy: AbstractSourceElementPositioningStrategy = DEFAULT,
) = DiagnosticFactory1DelegateProvider<A>(ERROR, positioningStrategy, this)

internal fun <A, B> KtDiagnosticsContainer.error2Compat(
  positioningStrategy: AbstractSourceElementPositioningStrategy = DEFAULT,
) = DiagnosticFactory2DelegateProvider<A, B>(ERROR, positioningStrategy, this)

internal fun KtDiagnosticsContainer.warning0Compat(
  positioningStrategy: AbstractSourceElementPositioningStrategy = DEFAULT,
) = DiagnosticFactory0DelegateProvider(WARNING, positioningStrategy, this)

internal fun <A> KtDiagnosticsContainer.warning1Compat(
  positioningStrategy: AbstractSourceElementPositioningStrategy = DEFAULT,
) = DiagnosticFactory1DelegateProvider<A>(WARNING, positioningStrategy, this)
