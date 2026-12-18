// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.compat

import org.jetbrains.kotlin.config.LanguageFeature
import org.jetbrains.kotlin.diagnostics.KtDiagnostic
import org.jetbrains.kotlin.diagnostics.KtDiagnosticWithoutSource
import org.jetbrains.kotlin.diagnostics.KtLightDiagnosticWithParameters1
import org.jetbrains.kotlin.diagnostics.KtLightDiagnosticWithParameters2
import org.jetbrains.kotlin.diagnostics.KtLightDiagnosticWithParameters3
import org.jetbrains.kotlin.diagnostics.KtLightDiagnosticWithParameters4
import org.jetbrains.kotlin.diagnostics.KtLightSimpleDiagnostic
import org.jetbrains.kotlin.diagnostics.KtOffsetsOnlyDiagnosticWithParameters1
import org.jetbrains.kotlin.diagnostics.KtOffsetsOnlyDiagnosticWithParameters2
import org.jetbrains.kotlin.diagnostics.KtOffsetsOnlyDiagnosticWithParameters3
import org.jetbrains.kotlin.diagnostics.KtOffsetsOnlyDiagnosticWithParameters4
import org.jetbrains.kotlin.diagnostics.KtOffsetsOnlySimpleDiagnostic
import org.jetbrains.kotlin.diagnostics.KtPsiDiagnosticWithParameters1
import org.jetbrains.kotlin.diagnostics.KtPsiDiagnosticWithParameters2
import org.jetbrains.kotlin.diagnostics.KtPsiDiagnosticWithParameters3
import org.jetbrains.kotlin.diagnostics.KtPsiDiagnosticWithParameters4
import org.jetbrains.kotlin.diagnostics.KtPsiSimpleDiagnostic
import org.jetbrains.kotlin.diagnostics.Severity
import org.jetbrains.kotlin.fir.declarations.FirNamedFunction
import org.jetbrains.kotlin.fir.symbols.impl.FirCallableSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirClassSymbol
import org.jetbrains.kotlin.ir.declarations.IrModuleFragment
import org.jetbrains.kotlin.ir.declarations.IrPackageFragment
import org.jetbrains.kotlin.ir.declarations.createEmptyExternalPackageFragment
import org.jetbrains.kotlin.name.FqName

@CompatApi(
  since = "2.5.0-dev-6084",
  reason = CompatApi.Reason.ABI_CHANGE,
  message =
    """
        Diagnostic classes were merged into one class per parameter count
        https://github.com/JetBrains/kotlin/commit/933301c8ce1d
      """,
)
public actual fun KtDiagnostic.withSeverity(severity: Severity): KtDiagnostic =
  when (this) {
    is KtPsiSimpleDiagnostic -> copy(severity = severity)
    is KtPsiDiagnosticWithParameters1<*> -> copy(severity = severity)
    is KtPsiDiagnosticWithParameters2<*, *> -> copy(severity = severity)
    is KtPsiDiagnosticWithParameters3<*, *, *> -> copy(severity = severity)
    is KtPsiDiagnosticWithParameters4<*, *, *, *> -> copy(severity = severity)
    is KtLightSimpleDiagnostic -> copy(severity = severity)
    is KtLightDiagnosticWithParameters1<*> -> copy(severity = severity)
    is KtLightDiagnosticWithParameters2<*, *> -> copy(severity = severity)
    is KtLightDiagnosticWithParameters3<*, *, *> -> copy(severity = severity)
    is KtLightDiagnosticWithParameters4<*, *, *, *> -> copy(severity = severity)
    is KtOffsetsOnlySimpleDiagnostic -> copy(severity = severity)
    is KtOffsetsOnlyDiagnosticWithParameters1<*> -> copy(severity = severity)
    is KtOffsetsOnlyDiagnosticWithParameters2<*, *> -> copy(severity = severity)
    is KtOffsetsOnlyDiagnosticWithParameters3<*, *, *> -> copy(severity = severity)
    is KtOffsetsOnlyDiagnosticWithParameters4<*, *, *, *> -> copy(severity = severity)
    is KtDiagnosticWithoutSource -> withSeverity(severity)
    else -> this
  }

@CompatApi(
  since = "2.5.0-dev-498",
  reason = CompatApi.Reason.ABI_CHANGE,
  message =
    "createEmptyExternalPackageFragment now takes IrModuleFragment instead of ModuleDescriptor",
)
public actual fun IrModuleFragment.createEmptyExternalPackageFragment(
  packageName: FqName,
): IrPackageFragment = createEmptyExternalPackageFragment(descriptor, packageName)

@CompatApi(
  since = "2.5.0-dev-6460",
  reason = CompatApi.Reason.COMPAT,
  message = "The 2.5.0-dev-6460 adapter reads LanguageFeature.CompanionBlocks",
)
public actual val companionBlocksFeature: LanguageFeature?
  get() = null

@CompatApi(
  since = "2.5.0-dev-6460",
  reason = CompatApi.Reason.COMPAT,
  message =
    "The 2.5.0-dev-6460 adapter reads FirCallableSymbol.isCompanionBlockMember. Older adapters report false.",
)
public actual val FirCallableSymbol<*>.isCompanionBlockMember: Boolean
  get() = false

@CompatApi(
  since = "2.5.0-dev-6460",
  reason = CompatApi.Reason.COMPAT,
  message =
    "Companion-block functions require a receiverless FIR copy, static status, and containingClassForStaticMemberAttr. Implemented by the 2.5.0-dev-6460 adapter.",
)
public actual fun FirNamedFunction.markAsCompanionBlockMember(
  owner: FirClassSymbol<*>,
): FirNamedFunction {
  error("Companion-block generation requires Kotlin 2.5.0-dev-6460 or later.")
}
