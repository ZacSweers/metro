// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.compat

import org.jetbrains.kotlin.config.LanguageFeature
import org.jetbrains.kotlin.diagnostics.KtDiagnostic
import org.jetbrains.kotlin.diagnostics.KtDiagnosticWithParameters1
import org.jetbrains.kotlin.diagnostics.KtDiagnosticWithParameters2
import org.jetbrains.kotlin.diagnostics.KtDiagnosticWithParameters3
import org.jetbrains.kotlin.diagnostics.KtDiagnosticWithParameters4
import org.jetbrains.kotlin.diagnostics.KtDiagnosticWithoutSource
import org.jetbrains.kotlin.diagnostics.KtSimpleDiagnostic
import org.jetbrains.kotlin.diagnostics.Severity
import org.jetbrains.kotlin.fir.containingClassForStaticMemberAttr
import org.jetbrains.kotlin.fir.declarations.FirNamedFunction
import org.jetbrains.kotlin.fir.declarations.builder.buildNamedFunctionCopy
import org.jetbrains.kotlin.fir.declarations.impl.FirDeclarationStatusImpl
import org.jetbrains.kotlin.fir.declarations.utils.isCompanionBlockMember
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
    is KtSimpleDiagnostic -> copy(severity = severity)
    is KtDiagnosticWithParameters1<*> -> copy(severity = severity)
    is KtDiagnosticWithParameters2<*, *> -> copy(severity = severity)
    is KtDiagnosticWithParameters3<*, *, *> -> copy(severity = severity)
    is KtDiagnosticWithParameters4<*, *, *, *> -> copy(severity = severity)
    is KtDiagnosticWithoutSource -> withSeverity(severity)
  }

@CompatApi(
  since = "2.5.0-dev-498",
  reason = CompatApi.Reason.ABI_CHANGE,
  message =
    "createEmptyExternalPackageFragment now takes IrModuleFragment instead of ModuleDescriptor",
)
public actual fun IrModuleFragment.createEmptyExternalPackageFragment(
  packageName: FqName,
): IrPackageFragment = createEmptyExternalPackageFragment(this, packageName)

@CompatApi(
  since = "2.5.0-dev-6460",
  reason = CompatApi.Reason.COMPAT,
  message = "The 2.5.0-dev-6460 adapter reads LanguageFeature.CompanionBlocks",
)
public actual val companionBlocksFeature: LanguageFeature?
  get() = LanguageFeature.CompanionBlocks

@CompatApi(
  since = "2.5.0-dev-6460",
  reason = CompatApi.Reason.COMPAT,
  message =
    "The 2.5.0-dev-6460 adapter reads FirCallableSymbol.isCompanionBlockMember. Older adapters report false.",
)
public actual val FirCallableSymbol<*>.isCompanionBlockMember: Boolean
  get() = isCompanionBlockMember

@CompatApi(
  since = "2.5.0-dev-6460",
  reason = CompatApi.Reason.COMPAT,
  message =
    "Companion-block functions require a receiverless FIR copy, static status, and containingClassForStaticMemberAttr. Implemented by the 2.5.0-dev-6460 adapter.",
)
public actual fun FirNamedFunction.markAsCompanionBlockMember(
  owner: FirClassSymbol<*>,
): FirNamedFunction {
  // FIR sets the dispatch receiver type when it builds a declaration, so build a receiverless
  // copy.
  return buildNamedFunctionCopy(this) {
      symbol = this@markAsCompanionBlockMember.symbol
      dispatchReceiverType = null
      // The copy shares the original's status object. The original is discarded after this.
      (status as FirDeclarationStatusImpl).isStatic = true
    }
    .also { it.containingClassForStaticMemberAttr = owner.toLookupTag() }
}
