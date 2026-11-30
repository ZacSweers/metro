// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.compat

import org.jetbrains.kotlin.KtSourceFile
import org.jetbrains.kotlin.cli.common.messages.CompilerMessageSourceLocation
import org.jetbrains.kotlin.config.LanguageVersionSettings
import org.jetbrains.kotlin.diagnostics.AbstractKtDiagnosticFactory
import org.jetbrains.kotlin.diagnostics.DiagnosticContext
import org.jetbrains.kotlin.diagnostics.KtDiagnostic
import org.jetbrains.kotlin.diagnostics.KtDiagnosticWithoutSource
import org.jetbrains.kotlin.diagnostics.KtSourcelessDiagnosticFactory
import org.jetbrains.kotlin.diagnostics.Severity
import org.jetbrains.kotlin.fir.declarations.builder.FirNamedFunctionBuilder
import org.jetbrains.kotlin.fir.symbols.impl.FirClassLikeSymbol

@CompatApi(
  since = "2.3.20",
  reason = CompatApi.Reason.RENAMED,
  message = "FirSimpleFunctionBuilder was renamed to FirNamedFunctionBuilder",
)
public actual fun FirNamedFunctionBuilder.setSourceAndLocality(owner: FirClassLikeSymbol<*>) {
  // New in 2.3.20
  isLocal = false

  // We don't assign a source here. Even using fakeElement() still sometimes results in
  // using mismatched offsets, regardless of the kind
  source = null
}

@CompatApi(
  since = "2.3.20-Beta2",
  reason = CompatApi.Reason.COMPAT,
  message =
    "External repeatable annotations are not readable in IR until 2.3.20-Beta2. https://youtrack.jetbrains.com/issue/KT-83185",
)
public actual val supportsExternalRepeatableAnnotations: Boolean
  get() = true

@CompatApi(
  since = "2.3.20",
  reason = CompatApi.Reason.COMPAT,
  message =
    """
        IR doesn't support reporting source-less elements until 2.3.20.
        Note that this is somewhat fluid across the 2.3.20 dev builds
      """,
)
public actual val supportsSourcelessIrDiagnostics: Boolean
  get() = true

@CompatApi(
  since = "2.3.20",
  reason = CompatApi.Reason.COMPAT,
  message =
    "2.3.20 introduced source-aware declaration finders that automatically record backend plugin lookups for incremental compilation",
)
public actual val supportsAutomaticDeclarationFinderTracking: Boolean
  get() = true

@CompatApi(
  since = "2.3.20",
  reason = CompatApi.Reason.COMPAT,
  message = "Effective diagnostic severity is protected in Kotlin 2.3.0 and 2.3.10",
)
public actual fun AbstractKtDiagnosticFactory.getEffectiveSeverityCompat2(
  languageVersionSettings: LanguageVersionSettings,
): Severity? = getEffectiveSeverity(languageVersionSettings)

private interface DiagnosticContextCompat {
  val containingFile: KtSourceFile?
}

@CompatApi(
  since = "2.3.20-dev-7621",
  reason = CompatApi.Reason.COMPAT,
  message =
    """
        Compat backport for the new sourceless CompilerMessageSourceLocation
        https://github.com/JetBrains/kotlin/commit/5ba8a58457f2e6b4f8a943d0c17104cda6cd4484
      """,
)
public actual fun KtSourcelessDiagnosticFactory.createCompat2(
  message: String,
  location: CompilerMessageSourceLocation?,
  languageVersionSettings: LanguageVersionSettings,
): KtDiagnosticWithoutSource? {
  val context =
    object : DiagnosticContext, DiagnosticContextCompat {
      override val containingFile: KtSourceFile?
        get() = null

      override val containingFilePath: String?
        get() = containingFile?.path

      override fun isDiagnosticSuppressed(diagnostic: KtDiagnostic): Boolean = false

      override val languageVersionSettings: LanguageVersionSettings
        get() = languageVersionSettings
    }
  return create(message, location, context)
}

@CompatApi(
  since = "2.3.20",
  reason = CompatApi.Reason.COMPAT,
  message = "KtDiagnosticWithoutSource gained a couple extra properties",
)
public actual fun KtDiagnosticWithoutSource.withSeverity(
  severity: Severity,
): KtDiagnosticWithoutSource =
  KtDiagnosticWithoutSource(message, location, severity, factory, context)
