// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.compat

import dev.zacsweers.metro.compiler.compat.CompatApi.Reason
import org.jetbrains.kotlin.cli.common.messages.CompilerMessageSourceLocation
import org.jetbrains.kotlin.compiler.plugin.devkit.pluginGenerated
import org.jetbrains.kotlin.config.AnalysisFlags
import org.jetbrains.kotlin.config.LanguageVersionSettings
import org.jetbrains.kotlin.config.WarningLevel
import org.jetbrains.kotlin.diagnostics.AbstractKtDiagnosticFactory
import org.jetbrains.kotlin.diagnostics.KtDiagnosticWithoutSource
import org.jetbrains.kotlin.diagnostics.KtSourcelessDiagnosticFactory
import org.jetbrains.kotlin.diagnostics.Severity
import org.jetbrains.kotlin.fir.declarations.builder.FirNamedFunctionBuilder
import org.jetbrains.kotlin.fir.symbols.impl.FirClassLikeSymbol
import org.jetbrains.kotlin.ir.declarations.IrAnnotationContainer
import org.jetbrains.kotlin.ir.expressions.IrAnnotation

@CompatApi(
  since = "2.3.20",
  reason = Reason.RENAMED,
  message = "FirSimpleFunctionBuilder was renamed to FirNamedFunctionBuilder",
)
public actual fun FirNamedFunctionBuilder.setSourceAndLocality(owner: FirClassLikeSymbol<*>) {
  source = owner.source?.pluginGenerated()
}

@CompatApi(
  since = "2.3.20-Beta2",
  reason = Reason.COMPAT,
  message =
    "External repeatable annotations are not readable in IR until 2.3.20-Beta2. https://youtrack.jetbrains.com/issue/KT-83185",
)
public actual val supportsExternalRepeatableAnnotations: Boolean
  get() = false

@CompatApi(
  since = "2.3.20",
  reason = Reason.COMPAT,
  message =
    """
        IR doesn't support reporting source-less elements until 2.3.20.
        Note that this is somewhat fluid across the 2.3.20 dev builds
      """,
)
public actual val supportsSourcelessIrDiagnostics: Boolean
  get() = false

@CompatApi(
  since = "2.3.20",
  reason = Reason.COMPAT,
  message =
    "2.3.20 introduced source-aware declaration finders that automatically record backend plugin lookups for incremental compilation",
)
public actual val supportsAutomaticDeclarationFinderTracking: Boolean
  get() = false

@CompatApi(
  since = "2.3.20",
  reason = Reason.COMPAT,
  message = "Effective diagnostic severity is protected in Kotlin 2.3.0 and 2.3.10",
)
public actual fun AbstractKtDiagnosticFactory.getEffectiveSeverityCompat(
  languageVersionSettings: LanguageVersionSettings,
): Severity? {
  // Kotlin keeps this method protected on these compiler versions.
  return when (languageVersionSettings.getFlag(AnalysisFlags.warningLevels)[name]) {
    WarningLevel.Error -> Severity.ERROR
    WarningLevel.Warning -> Severity.FIXED_WARNING
    WarningLevel.Disabled -> null
    null -> severity
  }
}

@CompatApi(
  since = "2.3.20-dev-7621",
  reason = Reason.COMPAT,
  message =
    """
        Compat backport for the new sourceless CompilerMessageSourceLocation
        https://github.com/JetBrains/kotlin/commit/5ba8a58457f2e6b4f8a943d0c17104cda6cd4484
      """,
)
public actual fun KtSourcelessDiagnosticFactory.createCompat(
  message: String,
  location: CompilerMessageSourceLocation?,
  languageVersionSettings: LanguageVersionSettings,
): KtDiagnosticWithoutSource? = create(message, languageVersionSettings)

@CompatApi(
  since = "2.3.20",
  reason = Reason.COMPAT,
  message = "KtDiagnosticWithoutSource gained a couple extra properties",
)
public actual fun KtDiagnosticWithoutSource.withSeverity(
  severity: Severity,
): KtDiagnosticWithoutSource = KtDiagnosticWithoutSource(message, severity, factory)

@CompatApi(
  since = "2.4.0",
  reason = ABI_CHANGE,
  message = "2.4 changed IrAnnotationContainer.annotations from IrConstructorCall to IrAnnotation",
)
public actual fun IrAnnotationContainer.annotationsCompat(): List<IrAnnotation> = annotations
