// Copyright (C) 2025 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.compat

import org.jetbrains.kotlin.backend.common.extensions.IrGeneratedDeclarationsRegistrar
import org.jetbrains.kotlin.cli.common.messages.CompilerMessageSeverity
import org.jetbrains.kotlin.cli.common.messages.CompilerMessageSourceLocation
import org.jetbrains.kotlin.cli.common.messages.MessageCollector
import org.jetbrains.kotlin.config.CommonConfigurationKeys
import org.jetbrains.kotlin.config.CompilerConfiguration
import org.jetbrains.kotlin.config.LanguageFeature
import org.jetbrains.kotlin.config.LanguageVersionSettings
import org.jetbrains.kotlin.config.MessageCollectorAccess
import org.jetbrains.kotlin.diagnostics.AbstractKtDiagnosticFactory
import org.jetbrains.kotlin.diagnostics.KtDiagnostic
import org.jetbrains.kotlin.diagnostics.KtDiagnosticWithoutSource
import org.jetbrains.kotlin.diagnostics.KtSourcelessDiagnosticFactory
import org.jetbrains.kotlin.diagnostics.Severity
import org.jetbrains.kotlin.fir.declarations.FirFunction
import org.jetbrains.kotlin.fir.declarations.FirNamedFunction
import org.jetbrains.kotlin.fir.declarations.builder.FirNamedFunctionBuilder
import org.jetbrains.kotlin.fir.expressions.builder.FirResolvedQualifierBuilder
import org.jetbrains.kotlin.fir.extensions.FirSupertypeGenerationExtension
import org.jetbrains.kotlin.fir.extensions.PluginTypeResolver
import org.jetbrains.kotlin.fir.symbols.impl.FirCallableSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirClassLikeSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirClassSymbol
import org.jetbrains.kotlin.ir.IrElement
import org.jetbrains.kotlin.ir.declarations.IrAnnotationContainer
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.declarations.IrDeclaration
import org.jetbrains.kotlin.ir.declarations.IrDeclarationWithName
import org.jetbrains.kotlin.ir.declarations.IrFile
import org.jetbrains.kotlin.ir.declarations.IrModuleFragment
import org.jetbrains.kotlin.ir.declarations.IrMutableAnnotationContainer
import org.jetbrains.kotlin.ir.declarations.IrPackageFragment
import org.jetbrains.kotlin.ir.declarations.IrProperty
import org.jetbrains.kotlin.ir.expressions.IrAnnotation
import org.jetbrains.kotlin.ir.expressions.IrConstructorCall
import org.jetbrains.kotlin.ir.expressions.IrExpression
import org.jetbrains.kotlin.ir.util.KotlinLikeDumpOptions
import org.jetbrains.kotlin.name.ClassId
import org.jetbrains.kotlin.name.FqName
import org.jetbrains.kotlin.name.Name

/** Creates a compiler configuration with the default services required by this compiler. */
@CompatApi(
  since = "2.4.0",
  reason = CompatApi.Reason.ABI_CHANGE,
  message = "CompilerConfiguration.create() replaced direct construction",
)
public expect fun createCompilerConfiguration(): CompilerConfiguration

@CompatApi(
  since = "2.3.20",
  reason = CompatApi.Reason.RENAMED,
  message = "FirSimpleFunctionBuilder was renamed to FirNamedFunctionBuilder",
)
public expect fun FirNamedFunctionBuilder.setSourceAndLocality(owner: FirClassLikeSymbol<*>)

@CompatApi(
  since = "2.3.20-Beta2",
  reason = CompatApi.Reason.COMPAT,
  message =
    "External repeatable annotations are not readable in IR until 2.3.20-Beta2. https://youtrack.jetbrains.com/issue/KT-83185",
)
public expect val supportsExternalRepeatableAnnotations: Boolean

@CompatApi(
  since = "2.3.20",
  reason = CompatApi.Reason.COMPAT,
  message =
    """
        IR doesn't support reporting source-less elements until 2.3.20.
        Note that this is somewhat fluid across the 2.3.20 dev builds
      """,
)
public expect val supportsSourcelessIrDiagnostics: Boolean

@CompatApi(
  since = "2.3.20",
  reason = CompatApi.Reason.COMPAT,
  message =
    "2.3.20 introduced source-aware declaration finders that automatically record backend plugin lookups for incremental compilation",
)
public expect val supportsAutomaticDeclarationFinderTracking: Boolean

@CompatApi(
  since = "2.4.0",
  reason = CompatApi.Reason.COMPAT,
  message = "2.4.0 invalidates incremental compilation when annotation arguments change",
)
public expect val supportsAnnotationArgumentInvalidation: Boolean

@CompatApi(
  since = "2.4.20-dev-6138",
  reason = CompatApi.Reason.COMPAT,
  message = "2.4.20-dev-6138 supports Metro's metadata-visible IR-generated classes",
)
public expect val supportsIrGeneratedClasses: Boolean

/** Returns the configured severity, or `null` when the diagnostic is disabled. */
@CompatApi(
  since = "2.3.20",
  reason = CompatApi.Reason.COMPAT,
  message = "Effective diagnostic severity is protected in Kotlin 2.3.0 and 2.3.10",
)
public expect fun AbstractKtDiagnosticFactory.getEffectiveSeverityCompat2(
  languageVersionSettings: LanguageVersionSettings,
): Severity?

@CompatApi(
  since = "2.3.20-dev-7621",
  reason = CompatApi.Reason.COMPAT,
  message =
    """
        Compat backport for the new sourceless CompilerMessageSourceLocation
        https://github.com/JetBrains/kotlin/commit/5ba8a58457f2e6b4f8a943d0c17104cda6cd4484
      """,
)
public expect fun KtSourcelessDiagnosticFactory.createCompat2(
  message: String,
  location: CompilerMessageSourceLocation?,
  languageVersionSettings: LanguageVersionSettings,
): KtDiagnosticWithoutSource?

/** Returns a copy of this diagnostic with the given [severity]. */
@CompatApi(
  since = "2.5.0-dev-6084",
  reason = CompatApi.Reason.ABI_CHANGE,
  message =
    """
        Diagnostic classes were merged into one class per parameter count
        https://github.com/JetBrains/kotlin/commit/933301c8ce1d
      """,
)
public expect fun KtDiagnostic.withSeverity(severity: Severity): KtDiagnostic

/** Returns a copy of this diagnostic with the given [severity]. */
@CompatApi(
  since = "2.3.20",
  reason = CompatApi.Reason.COMPAT,
  message = "KtDiagnosticWithoutSource gained a couple extra properties",
)
public expect fun KtDiagnosticWithoutSource.withSeverity(
  severity: Severity,
): KtDiagnosticWithoutSource

@CompatApi(
  since = "2.4.20-dev-6138",
  reason = CompatApi.Reason.COMPAT,
  message = "2.4.20-dev-6138 supports metadata-visible IR-generated classes",
)
public expect fun IrGeneratedDeclarationsRegistrar.registerClassAsMetadataVisibleCompat(
  irClass: IrClass,
)

@CompatApi(
  since = "2.4.20-dev-6138",
  reason = CompatApi.Reason.COMPAT,
  message = "2.4.20-dev-6138 supports metadata-visible IR-generated properties",
)
public expect fun IrGeneratedDeclarationsRegistrar.registerPropertyAsMetadataVisibleCompat(
  irProperty: IrProperty,
)

/**
 * Marks IR-generated companion-block functions as static in Kotlin metadata after registering them.
 * Works around [KT-90383](https://youtrack.jetbrains.com/issue/KT-90383).
 */
@CompatApi(
  since = "2.5.0-dev-7307",
  reason = CompatApi.Reason.COMPAT,
  message = "KT-90383 messes up metadata for companion blocks",
)
public expect fun IrGeneratedDeclarationsRegistrar.workaroundCompanionBlockBugs():
  IrGeneratedDeclarationsRegistrar

/** Lets a FIR-generated file use normal output tracking for incremental compilation. */
@CompatApi(
  since = "2.5.0-dev-7307",
  reason = CompatApi.Reason.ABI_CHANGE,
  message = "fileForTopLevelPluginDeclarations moved from backend.common to ir",
)
public expect var IrFile.fileForTopLevelPluginDeclarationsCompat: Boolean

@CompatApi(
  since = "2.4.20-dev-3583",
  reason = CompatApi.Reason.ABI_CHANGE,
  message = "2.4.20-dev-3583 upstreamed custom Kotlin-like IR name rendering",
)
public expect fun IrElement.dumpKotlinLike(
  options: KotlinLikeDumpOptions,
  classNameTransformer: (context: IrDeclaration?, declaration: IrDeclarationWithName) -> String,
): String

/** Builds a fully qualified resolved qualifier for [classSymbol]. */
@CompatApi(
  since = "2.4.20-Beta2",
  reason = CompatApi.Reason.ABI_CHANGE,
  message = "FirResolvedQualifier.symbol was renamed and isFullyQualified was removed",
)
public expect fun FirResolvedQualifierBuilder.setSymbolAndQualifier(
  classId: ClassId,
  classSymbol: FirClassLikeSymbol<*>,
)

/** Creates an empty external package fragment using this module. */
@CompatApi(
  since = "2.5.0-dev-498",
  reason = CompatApi.Reason.ABI_CHANGE,
  message =
    "createEmptyExternalPackageFragment now takes IrModuleFragment instead of ModuleDescriptor",
)
public expect fun IrModuleFragment.createEmptyExternalPackageFragment(
  packageName: FqName,
): IrPackageFragment

@CompatApi(
  since = "2.4.20-Beta2",
  reason = CompatApi.Reason.ABI_CHANGE,
  message = "IrAnnotation arguments moved from getValueArgument(Name) to argumentMapping",
)
public expect fun IrConstructorCall.getAnnotationArgument(name: Name): IrExpression?

/** Whether Metro supports companion blocks with this adapter. */
@CompatApi(
  since = "2.5.0-dev-7307",
  reason = CompatApi.Reason.COMPAT,
  message =
    "Metro's companion-block support starts with the 2.5.0-dev-7307 adapter (Kotlin 2.5.0-Beta1). Older adapters report false.",
)
public expect val supportsCompanionBlocks: Boolean

/** Checks whether companion blocks are enabled for this compilation. */
@CompatApi(
  since = "2.5.0-dev-6460",
  reason = CompatApi.Reason.COMPAT,
  message = "The 2.5.0-dev-6460 adapter reads LanguageFeature.CompanionBlocks",
)
public expect val companionBlocksFeature: LanguageFeature?

/** Whether this callable is declared in a companion block. */
@CompatApi(
  since = "2.5.0-dev-6460",
  reason = CompatApi.Reason.COMPAT,
  message =
    "The 2.5.0-dev-6460 adapter reads FirCallableSymbol.isCompanionBlockMember. Older adapters report false.",
)
public expect val FirCallableSymbol<*>.isCompanionBlockMember: Boolean

/**
 * Returns a copy of this generated function as a companion-block member of [owner]. The copy keeps
 * the function's symbol. This takes [FirFunction] because the named-function type has different
 * names across supported compilers.
 */
@CompatApi(
  since = "2.5.0-dev-6460",
  reason = CompatApi.Reason.COMPAT,
  message =
    "Companion-block functions require a receiverless FIR copy, static status, and containingClassForStaticMemberAttr. Implemented by the 2.5.0-dev-6460 adapter.",
)
public expect fun FirNamedFunction.markAsCompanionBlockMember(
  owner: FirClassSymbol<*>,
): FirNamedFunction

@Suppress("DEPRECATION")
public expect fun FirSupertypeGenerationExtension.TypeResolveService.asPluginResolver():
  PluginTypeResolver

/**
 * Returns the compiler's configured [MessageCollector], or a non-silent fallback if no collector
 * was installed. Metro still needs a message sink before an IR/FIR diagnostic reporter exists, such
 * as while validating plugin options or reporting registrar-level debug output.
 */
@OptIn(MessageCollectorAccess::class)
@CompatApi(
  since = "2.4.20",
  reason = CompatApi.Reason.COMPAT,
  message = "MessageCollector access is being phased out in favor of diagnostic reporters",
)
public fun CompilerConfiguration.messageCollectorCompat2(): MessageCollector {
  // Do not fall back to PrintingMessageCollector here. It (and MessageRenderer) are CLI-only
  // classes that IDE kotlinc distributions don't ship, so referencing them throws
  // NoClassDefFoundError when the IDE's KtCompilerPluginsCache loads Metro's registrar and
  // no collector is configured (the IDE never configures one).
  return get(CommonConfigurationKeys.MESSAGE_COLLECTOR_KEY) ?: SystemErrMessageCollector()
}

/** A non-silent fallback collector that avoids CLI-only printing classes. */
private class SystemErrMessageCollector : MessageCollector {
  private var hasErrors = false

  override fun clear() {
    hasErrors = false
  }

  override fun report(
    severity: CompilerMessageSeverity,
    message: String,
    location: CompilerMessageSourceLocation?,
  ) {
    if (severity.isError) {
      hasErrors = true
    }
    val renderedLocation = location?.let { " ($it)" }.orEmpty()
    System.err.println("${severity.presentableName}: $message$renderedLocation")
  }

  override fun hasErrors(): Boolean = hasErrors
}

public interface CompatContext {

  public companion object : CompatContext {
    public fun create(): CompatContext = this
  }

  @CompatApi(
    since = "2.4.0",
    reason = CompatApi.Reason.ABI_CHANGE,
    message =
      "2.4 changed IrAnnotationContainer.annotations from IrConstructorCall to IrAnnotation",
  )
  public fun IrAnnotationContainer.addAnnotationCompat(annotation: IrConstructorCall) {
    this as IrMutableAnnotationContainer
    annotations += annotation as IrAnnotation
  }

  @CompatApi(
    since = "2.4.0",
    reason = CompatApi.Reason.ABI_CHANGE,
    message =
      "2.4 changed IrAnnotationContainer.annotations from IrConstructorCall to IrAnnotation",
  )
  public fun IrAnnotationContainer.annotationsCompat(): List<IrAnnotation> {
    val annotations: List<IrConstructorCall> = annotations
    @Suppress("UNCHECKED_CAST")
    return annotations as List<IrAnnotation>
  }

  @CompatApi(
    since = "2.4.0",
    reason = CompatApi.Reason.ABI_CHANGE,
    message =
      "2.4 changed IrAnnotationContainer.annotations from IrConstructorCall to IrAnnotation",
  )
  public fun IrAnnotationContainer.addAnnotationsCompat(annotations: List<IrConstructorCall>) {
    this as IrMutableAnnotationContainer
    @Suppress("UNCHECKED_CAST")
    this.annotations += annotations as List<IrAnnotation>
  }

  @CompatApi(
    since = "2.4.0",
    reason = CompatApi.Reason.ABI_CHANGE,
    message =
      "2.4 changed IrAnnotationContainer.annotations from IrConstructorCall to IrAnnotation",
  )
  public fun IrAnnotationContainer.replaceAnnotationsCompat(annotations: List<IrConstructorCall>) {
    this as IrMutableAnnotationContainer
    @Suppress("UNCHECKED_CAST")
    this.annotations = annotations as List<IrAnnotation>
  }
}

internal annotation class CompatApi(
  val since: String,
  val reason: Reason,
  val message: String = "",
) {
  enum class Reason {
    DELETED,
    RENAMED,
    ABI_CHANGE,
    COMPAT,
  }
}
