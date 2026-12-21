// Copyright (C) 2025 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.compat.k2320

import dev.zacsweers.metro.compiler.compat.CompatContext
import dev.zacsweers.metro.compiler.compat.k230.CompatContextImpl as DelegateType
import org.jetbrains.kotlin.GeneratedDeclarationKey
import org.jetbrains.kotlin.backend.common.extensions.DeclarationFinder
import org.jetbrains.kotlin.backend.common.extensions.IrPluginContext
import org.jetbrains.kotlin.cli.common.messages.CompilerMessageSourceLocation
import org.jetbrains.kotlin.config.LanguageVersionSettings
import org.jetbrains.kotlin.descriptors.Modality
import org.jetbrains.kotlin.descriptors.Visibilities
import org.jetbrains.kotlin.descriptors.Visibility
import org.jetbrains.kotlin.diagnostics.AbstractKtDiagnosticFactory
import org.jetbrains.kotlin.diagnostics.DiagnosticContext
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
import org.jetbrains.kotlin.diagnostics.KtSourcelessDiagnosticFactory
import org.jetbrains.kotlin.diagnostics.Severity
import org.jetbrains.kotlin.fir.declarations.FirDeclarationOrigin
import org.jetbrains.kotlin.fir.declarations.FirFunction
import org.jetbrains.kotlin.fir.declarations.FirNamedFunction
import org.jetbrains.kotlin.fir.declarations.FirResolvePhase
import org.jetbrains.kotlin.fir.declarations.FirTypeParameter
import org.jetbrains.kotlin.fir.declarations.FirTypeParameterRef
import org.jetbrains.kotlin.fir.declarations.FirValueParameter
import org.jetbrains.kotlin.fir.declarations.builder.FirNamedFunctionBuilder
import org.jetbrains.kotlin.fir.declarations.builder.buildNamedFunction
import org.jetbrains.kotlin.fir.declarations.impl.FirResolvedDeclarationStatusImpl
import org.jetbrains.kotlin.fir.extensions.ExperimentalTopLevelDeclarationsGenerationApi
import org.jetbrains.kotlin.fir.extensions.FirDeclarationGenerationExtension
import org.jetbrains.kotlin.fir.extensions.FirExtension
import org.jetbrains.kotlin.fir.moduleData
import org.jetbrains.kotlin.fir.plugin.SimpleFunctionBuildingContext
import org.jetbrains.kotlin.fir.plugin.createMemberFunction as createMemberFunctionNative
import org.jetbrains.kotlin.fir.plugin.createTopLevelFunction as createTopLevelFunctionNative
import org.jetbrains.kotlin.fir.symbols.impl.FirClassLikeSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirClassSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirNamedFunctionSymbol
import org.jetbrains.kotlin.fir.toEffectiveVisibility
import org.jetbrains.kotlin.fir.toFirResolvedTypeRef
import org.jetbrains.kotlin.fir.types.ConeKotlinType
import org.jetbrains.kotlin.fir.types.constructType
import org.jetbrains.kotlin.ir.IrDiagnosticReporter
import org.jetbrains.kotlin.ir.builders.declarations.IrFieldBuilder
import org.jetbrains.kotlin.ir.builders.declarations.addBackingField
import org.jetbrains.kotlin.ir.declarations.IrField
import org.jetbrains.kotlin.ir.declarations.IrFile
import org.jetbrains.kotlin.ir.declarations.IrProperty
import org.jetbrains.kotlin.ir.symbols.IrClassSymbol
import org.jetbrains.kotlin.ir.symbols.IrConstructorSymbol
import org.jetbrains.kotlin.ir.symbols.IrPropertySymbol
import org.jetbrains.kotlin.ir.symbols.IrSimpleFunctionSymbol
import org.jetbrains.kotlin.ir.symbols.IrSymbol
import org.jetbrains.kotlin.name.CallableId
import org.jetbrains.kotlin.name.ClassId
import org.jetbrains.kotlin.name.Name

public class CompatContextImpl : CompatContext by DelegateType() {
  override fun KtDiagnostic.withSeverityCompat(severity: Severity): KtDiagnostic {
    return when (this) {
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
      is KtDiagnosticWithoutSource ->
        KtDiagnosticWithoutSource(message, location, severity, factory, context)
    }
  }

  override val supportsAutomaticDeclarationFinderTracking: Boolean = true

  override fun AbstractKtDiagnosticFactory.getEffectiveSeverityCompat(
    languageVersionSettings: LanguageVersionSettings,
  ): Severity? {
    return getEffectiveSeverity(languageVersionSettings)
  }

  override fun FirFunction.isNamedFunction(): Boolean {
    return this is FirNamedFunction
  }

  @ExperimentalTopLevelDeclarationsGenerationApi
  override fun FirExtension.createTopLevelFunction(
    key: GeneratedDeclarationKey,
    callableId: CallableId,
    returnType: ConeKotlinType,
    containingFileName: String?,
    config: SimpleFunctionBuildingContext.() -> Unit,
  ): FirFunction {
    return createTopLevelFunctionNative(key, callableId, returnType, containingFileName, config)
  }

  @ExperimentalTopLevelDeclarationsGenerationApi
  override fun FirExtension.createTopLevelFunction(
    key: GeneratedDeclarationKey,
    callableId: CallableId,
    returnTypeProvider: (List<FirTypeParameter>) -> ConeKotlinType,
    containingFileName: String?,
    config: SimpleFunctionBuildingContext.() -> Unit,
  ): FirFunction {
    return createTopLevelFunctionNative(
      key,
      callableId,
      returnTypeProvider,
      containingFileName,
      config,
    )
  }

  override fun FirExtension.createMemberFunction(
    owner: FirClassSymbol<*>,
    key: GeneratedDeclarationKey,
    name: Name,
    returnType: ConeKotlinType,
    config: SimpleFunctionBuildingContext.() -> Unit,
  ): FirFunction {
    return createMemberFunctionNative(owner, key, name, returnType, config)
  }

  override fun FirExtension.createMemberFunction(
    owner: FirClassSymbol<*>,
    key: GeneratedDeclarationKey,
    name: Name,
    returnTypeProvider: (List<FirTypeParameter>) -> ConeKotlinType,
    config: SimpleFunctionBuildingContext.() -> Unit,
  ): FirFunction {
    return createMemberFunctionNative(owner, key, name, returnTypeProvider, config)
  }

  override fun FirDeclarationGenerationExtension.buildMemberFunction(
    owner: FirClassLikeSymbol<*>,
    returnTypeProvider: (List<FirTypeParameterRef>) -> ConeKotlinType,
    callableId: CallableId,
    origin: FirDeclarationOrigin,
    visibility: Visibility,
    modality: Modality,
    body: CompatContext.FunctionBuilderScope.() -> Unit,
  ): FirFunction {
    return buildMemberFunctionWithStatus(owner, returnTypeProvider, callableId, origin, body) {
      status =
        FirResolvedDeclarationStatusImpl(
          visibility,
          modality,
          Visibilities.Public.toEffectiveVisibility(owner, forClass = true),
        )
    }
  }

  override fun IrProperty.addBackingFieldCompat(builder: IrFieldBuilder.() -> Unit): IrField {
    return addBackingField(builder)
  }

  override val supportsExternalRepeatableAnnotations: Boolean = true
  override val supportsSourcelessIrDiagnostics: Boolean = true

  override fun KtSourcelessDiagnosticFactory.createCompat(
    message: String,
    location: CompilerMessageSourceLocation?,
    languageVersionSettings: LanguageVersionSettings,
  ): KtDiagnosticWithoutSource? {
    val context =
      object : DiagnosticContext {
        override val containingFilePath: String?
          get() = null

        override fun isDiagnosticSuppressed(diagnostic: KtDiagnostic): Boolean = false

        override val languageVersionSettings: LanguageVersionSettings
          get() = languageVersionSettings
      }
    return create(message, location, context)
  }

  override fun IrDiagnosticReporter.reportCompat(
    factory: KtSourcelessDiagnosticFactory,
    message: String,
  ) {
    report(factory, message)
  }

  override fun IrPluginContext.finderForBuiltinsCompat(): CompatContext.DeclarationFinderCompat {
    return ReferenceApiDeclarationFinderCompat(finderForBuiltins())
  }

  override fun IrPluginContext.finderForSourceCompat(
    fromFile: IrFile,
  ): CompatContext.DeclarationFinderCompat {
    return ReferenceApiDeclarationFinderCompat(finderForSource(fromFile))
  }

  public class Factory : CompatContext.Factory {
    override val minVersion: String = "2.3.20"

    override fun create(): CompatContext = CompatContextImpl()
  }
}

private class ReferenceApiDeclarationFinderCompat(private val delegate: DeclarationFinder) :
  CompatContext.DeclarationFinderCompat {
  override fun findClass(classId: ClassId): IrClassSymbol? {
    return delegate.findClass(classId)
  }

  override fun findClassifier(classId: ClassId): IrSymbol? {
    return delegate.findClass(classId)
  }

  override fun findConstructors(classId: ClassId): Collection<IrConstructorSymbol> {
    return delegate.findConstructors(classId)
  }

  override fun findFunctions(callableId: CallableId): Collection<IrSimpleFunctionSymbol> {
    return delegate.findFunctions(callableId)
  }

  override fun findProperties(callableId: CallableId): Collection<IrPropertySymbol> {
    return delegate.findProperties(callableId)
  }
}

/**
 * Builds a member function for [CompatContext.buildMemberFunction]. [setStatus] sets the builder's
 * status. Kotlin 2.5.20 gave callables their own status classes, so its adapter passes a different
 * status.
 */
public fun FirDeclarationGenerationExtension.buildMemberFunctionWithStatus(
  owner: FirClassLikeSymbol<*>,
  returnTypeProvider: (List<FirTypeParameterRef>) -> ConeKotlinType,
  callableId: CallableId,
  origin: FirDeclarationOrigin,
  body: CompatContext.FunctionBuilderScope.() -> Unit,
  setStatus: FirNamedFunctionBuilder.() -> Unit,
): FirFunction {
  return buildNamedFunction {
    resolvePhase = FirResolvePhase.BODY_RESOLVE
    moduleData = session.moduleData
    this.origin = origin

    // New in 2.3.20
    this.isLocal = false

    // We don't assign a source here. Even using fakeElement() still sometimes results in
    // using mismatched offsets, regardless of the kind
    source = null

    val functionSymbol = FirNamedFunctionSymbol(callableId)
    symbol = functionSymbol
    name = callableId.callableName

    setStatus()

    dispatchReceiverType = owner.constructType()

    FunctionBuilderScopeImpl(this).body()

    // Must go after body() because type parameters are added there
    this.returnTypeRef = returnTypeProvider(typeParameters).toFirResolvedTypeRef()
  }
}

private class FunctionBuilderScopeImpl(private val builder: FirNamedFunctionBuilder) :
  CompatContext.FunctionBuilderScope {
  override val symbol: FirNamedFunctionSymbol
    get() = builder.symbol

  override val typeParameters: MutableList<FirTypeParameter>
    get() = builder.typeParameters

  override val valueParameters: MutableList<FirValueParameter>
    get() = builder.valueParameters
}
