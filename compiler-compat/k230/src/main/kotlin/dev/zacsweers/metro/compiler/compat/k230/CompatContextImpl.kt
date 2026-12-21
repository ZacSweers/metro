// Copyright (C) 2025 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.compat.k230

import dev.zacsweers.metro.compiler.compat.CompatContext
import dev.zacsweers.metro.compiler.compat.CompatTypeResolver
import dev.zacsweers.metro.compiler.compat.DiagnosticPosition
import dev.zacsweers.metro.compiler.compat.FirSupertypeGenerator
import dev.zacsweers.metro.compiler.compat.IrGeneratedDeclarationsRegistrarCompat
import kotlin.reflect.KClass
import org.jetbrains.kotlin.AbstractKtSourceElement
import org.jetbrains.kotlin.GeneratedDeclarationKey
import org.jetbrains.kotlin.KtFakeSourceElementKind
import org.jetbrains.kotlin.KtSourceElement
import org.jetbrains.kotlin.KtSourceElementOffsetStrategy
import org.jetbrains.kotlin.backend.common.extensions.IrGenerationExtension
import org.jetbrains.kotlin.backend.common.extensions.IrPluginContext
import org.jetbrains.kotlin.backend.common.fileForTopLevelPluginDeclarations
import org.jetbrains.kotlin.cli.common.messages.CompilerMessageSeverity
import org.jetbrains.kotlin.cli.common.messages.CompilerMessageSourceLocation
import org.jetbrains.kotlin.cli.common.messages.MessageCollector
import org.jetbrains.kotlin.compiler.plugin.CompilerPluginRegistrar
import org.jetbrains.kotlin.config.AnalysisFlags
import org.jetbrains.kotlin.config.CommonConfigurationKeys
import org.jetbrains.kotlin.config.CompilerConfiguration
import org.jetbrains.kotlin.config.LanguageVersionSettings
import org.jetbrains.kotlin.config.WarningLevel
import org.jetbrains.kotlin.descriptors.EffectiveVisibility
import org.jetbrains.kotlin.descriptors.Modality
import org.jetbrains.kotlin.descriptors.Visibilities
import org.jetbrains.kotlin.descriptors.Visibility
import org.jetbrains.kotlin.descriptors.impl.EmptyPackageFragmentDescriptor
import org.jetbrains.kotlin.diagnostics.AbstractKtDiagnosticFactory
import org.jetbrains.kotlin.diagnostics.AbstractSourceElementPositioningStrategy
import org.jetbrains.kotlin.diagnostics.DiagnosticContext
import org.jetbrains.kotlin.diagnostics.DiagnosticFactory0DelegateProvider
import org.jetbrains.kotlin.diagnostics.DiagnosticFactory1DelegateProvider
import org.jetbrains.kotlin.diagnostics.DiagnosticFactory2DelegateProvider
import org.jetbrains.kotlin.diagnostics.DiagnosticReporter
import org.jetbrains.kotlin.diagnostics.KtDiagnostic
import org.jetbrains.kotlin.diagnostics.KtDiagnosticFactory0
import org.jetbrains.kotlin.diagnostics.KtDiagnosticFactory1
import org.jetbrains.kotlin.diagnostics.KtDiagnosticFactory2
import org.jetbrains.kotlin.diagnostics.KtDiagnosticWithoutSource
import org.jetbrains.kotlin.diagnostics.KtDiagnosticsContainer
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
import org.jetbrains.kotlin.diagnostics.SourceElementPositioningStrategies
import org.jetbrains.kotlin.diagnostics.reportOn
import org.jetbrains.kotlin.fakeElement as fakeElementNative
import org.jetbrains.kotlin.fir.FirAnnotationContainer
import org.jetbrains.kotlin.fir.FirElement
import org.jetbrains.kotlin.fir.FirSession
import org.jetbrains.kotlin.fir.copy
import org.jetbrains.kotlin.fir.declarations.DeprecationsProvider
import org.jetbrains.kotlin.fir.declarations.FirClassLikeDeclaration
import org.jetbrains.kotlin.fir.declarations.FirDeclarationOrigin
import org.jetbrains.kotlin.fir.declarations.FirDeclarationStatus
import org.jetbrains.kotlin.fir.declarations.FirFile
import org.jetbrains.kotlin.fir.declarations.FirFunction
import org.jetbrains.kotlin.fir.declarations.FirRegularClass
import org.jetbrains.kotlin.fir.declarations.FirResolvePhase
import org.jetbrains.kotlin.fir.declarations.FirSimpleFunction
import org.jetbrains.kotlin.fir.declarations.FirTypeParameter
import org.jetbrains.kotlin.fir.declarations.FirTypeParameterRef
import org.jetbrains.kotlin.fir.declarations.FirValueParameter
import org.jetbrains.kotlin.fir.declarations.builder.FirSimpleFunctionBuilder
import org.jetbrains.kotlin.fir.declarations.builder.FirValueParameterBuilder
import org.jetbrains.kotlin.fir.declarations.builder.buildSimpleFunction
import org.jetbrains.kotlin.fir.declarations.builder.buildValueParameterCopy
import org.jetbrains.kotlin.fir.declarations.getBooleanArgument
import org.jetbrains.kotlin.fir.declarations.getDeprecationsProvider
import org.jetbrains.kotlin.fir.declarations.getStringArgument
import org.jetbrains.kotlin.fir.declarations.impl.FirResolvedDeclarationStatusImpl
import org.jetbrains.kotlin.fir.declarations.result
import org.jetbrains.kotlin.fir.expressions.FirAnnotation
import org.jetbrains.kotlin.fir.expressions.FirExpression
import org.jetbrains.kotlin.fir.expressions.FirExpressionEvaluator
import org.jetbrains.kotlin.fir.expressions.FirResolvedQualifier
import org.jetbrains.kotlin.fir.expressions.PrivateConstantEvaluatorAPI
import org.jetbrains.kotlin.fir.expressions.builder.buildResolvedQualifier
import org.jetbrains.kotlin.fir.extensions.DeclarationGenerationContext
import org.jetbrains.kotlin.fir.extensions.ExperimentalSupertypesGenerationApi
import org.jetbrains.kotlin.fir.extensions.ExperimentalTopLevelDeclarationsGenerationApi
import org.jetbrains.kotlin.fir.extensions.FirDeclarationGenerationExtension
import org.jetbrains.kotlin.fir.extensions.FirDeclarationPredicateRegistrar
import org.jetbrains.kotlin.fir.extensions.FirExtension
import org.jetbrains.kotlin.fir.extensions.FirExtensionRegistrar
import org.jetbrains.kotlin.fir.extensions.FirExtensionRegistrarAdapter
import org.jetbrains.kotlin.fir.extensions.FirSupertypeGenerationExtension
import org.jetbrains.kotlin.fir.moduleData
import org.jetbrains.kotlin.fir.plugin.ClassBuildingContext
import org.jetbrains.kotlin.fir.plugin.SimpleFunctionBuildingContext
import org.jetbrains.kotlin.fir.plugin.createMemberFunction as createMemberFunctionNative
import org.jetbrains.kotlin.fir.plugin.createTopLevelFunction as createTopLevelFunctionNative
import org.jetbrains.kotlin.fir.resolve.SupertypeSupplier
import org.jetbrains.kotlin.fir.resolve.TypeResolutionConfiguration
import org.jetbrains.kotlin.fir.resolve.typeResolver
import org.jetbrains.kotlin.fir.scopes.FirScope
import org.jetbrains.kotlin.fir.symbols.impl.FirCallableSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirClassLikeSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirClassSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirNamedFunctionSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirTypeParameterSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirValueParameterSymbol
import org.jetbrains.kotlin.fir.toEffectiveVisibility
import org.jetbrains.kotlin.fir.toFirResolvedTypeRef
import org.jetbrains.kotlin.fir.types.ConeKotlinType
import org.jetbrains.kotlin.fir.types.ConeTypeParameterType
import org.jetbrains.kotlin.fir.types.FirResolvedTypeRef
import org.jetbrains.kotlin.fir.types.FirTypeRef
import org.jetbrains.kotlin.fir.types.constructType
import org.jetbrains.kotlin.ir.IrDiagnosticReporter
import org.jetbrains.kotlin.ir.IrElement
import org.jetbrains.kotlin.ir.IrFileEntry
import org.jetbrains.kotlin.ir.builders.IrBuilder
import org.jetbrains.kotlin.ir.builders.declarations.IrFieldBuilder
import org.jetbrains.kotlin.ir.builders.declarations.addBackingField
import org.jetbrains.kotlin.ir.builders.irCallConstructor
import org.jetbrains.kotlin.ir.declarations.IrAnnotationContainer
import org.jetbrains.kotlin.ir.declarations.IrDeclaration
import org.jetbrains.kotlin.ir.declarations.IrDeclarationParent
import org.jetbrains.kotlin.ir.declarations.IrDeclarationWithName
import org.jetbrains.kotlin.ir.declarations.IrField
import org.jetbrains.kotlin.ir.declarations.IrFile
import org.jetbrains.kotlin.ir.declarations.IrFunction
import org.jetbrains.kotlin.ir.declarations.IrModuleFragment
import org.jetbrains.kotlin.ir.declarations.IrMutableAnnotationContainer
import org.jetbrains.kotlin.ir.declarations.IrPackageFragment
import org.jetbrains.kotlin.ir.declarations.IrProperty
import org.jetbrains.kotlin.ir.declarations.IrValueParameter
import org.jetbrains.kotlin.ir.declarations.createEmptyExternalPackageFragment as createEmptyExternalPackageFragmentNative
import org.jetbrains.kotlin.ir.declarations.impl.IrFileImpl
import org.jetbrains.kotlin.ir.declarations.moduleDescriptor
import org.jetbrains.kotlin.ir.expressions.IrConstructorCall
import org.jetbrains.kotlin.ir.expressions.IrExpression
import org.jetbrains.kotlin.ir.symbols.IrClassSymbol
import org.jetbrains.kotlin.ir.symbols.IrConstructorSymbol
import org.jetbrains.kotlin.ir.symbols.IrPropertySymbol
import org.jetbrains.kotlin.ir.symbols.IrSimpleFunctionSymbol
import org.jetbrains.kotlin.ir.symbols.IrSymbol
import org.jetbrains.kotlin.ir.symbols.IrTypeParameterSymbol
import org.jetbrains.kotlin.ir.symbols.impl.DescriptorlessExternalPackageFragmentSymbol
import org.jetbrains.kotlin.ir.types.IrType
import org.jetbrains.kotlin.ir.util.KotlinLikeDumpOptions
import org.jetbrains.kotlin.ir.util.TypeRemapper
import org.jetbrains.kotlin.ir.util.copyParametersFrom
import org.jetbrains.kotlin.ir.util.copyTo
import org.jetbrains.kotlin.ir.util.deepCopyWithSymbols
import org.jetbrains.kotlin.ir.util.getValueArgument as getValueArgumentNative
import org.jetbrains.kotlin.library.KOTLIN_JS_STDLIB_NAME
import org.jetbrains.kotlin.name.CallableId
import org.jetbrains.kotlin.name.ClassId
import org.jetbrains.kotlin.name.FqName
import org.jetbrains.kotlin.name.Name
import org.jetbrains.kotlin.util.PrivateForInline

public class CompatContextImpl : CompatContext {
  override fun typeParameterSymbol(type: ConeTypeParameterType): FirTypeParameterSymbol =
    type.lookupTag.typeParameterSymbol

  override val FirClassLikeSymbol<*>.isInnerCompat: Boolean
    get() = rawStatus.isInner

  override val FirClassLikeSymbol<*>.modalityCompat: Modality
    get() = resolvedStatus.modality

  override val FirClassLikeSymbol<*>.effectiveVisibilityCompat: EffectiveVisibility
    get() = resolvedStatus.effectiveVisibility

  override val FirCallableSymbol<*>.isLateInitCompat: Boolean
    get() = rawStatus.isLateInit

  override val FirCallableSymbol<*>.isConstCompat: Boolean
    get() = rawStatus.isConst

  override val FirCallableSymbol<*>.isInlineCompat: Boolean
    get() = rawStatus.isInline

  override val FirCallableSymbol<*>.isOverrideCompat: Boolean
    get() = resolvedStatus.isOverride

  override val FirClassLikeSymbol<*>.rawClassStatusCompat: FirDeclarationStatus
    get() = rawStatus

  override val FirCallableSymbol<*>.rawCallableStatusCompat: FirDeclarationStatus
    get() = rawStatus

  override val FirClassLikeSymbol<*>.isCompanionCompat: Boolean
    get() = rawStatus.isCompanion

  override val FirCallableSymbol<*>.isRawOverrideCompat: Boolean
    get() = rawStatus.isOverride

  override val FirCallableSymbol<*>.isRawOperatorCompat: Boolean
    get() = rawStatus.isOperator

  override val FirCallableSymbol<*>.isRawSuspendCompat: Boolean
    get() = rawStatus.isSuspend

  override val FirCallableSymbol<*>.resolvedStatusCompat: FirDeclarationStatus
    get() = resolvedStatus

  override fun SimpleFunctionBuildingContext.setFunctionFlagsCompat(
    override: Boolean,
    operator: Boolean,
    suspend: Boolean,
  ) {
    status {
      isOverride = override
      isOperator = operator
      isSuspend = suspend
    }
  }

  override fun ClassBuildingContext.markFunInterfaceCompat() {
    status { isFun = true }
  }

  override fun KtDiagnosticsContainer.diagnosticFactory0Compat(
    severity: Severity,
    positioningStrategy: DiagnosticPosition,
    psiType: KClass<*>,
  ): DiagnosticFactory0DelegateProvider =
    DiagnosticFactory0DelegateProvider(
      severity,
      positioningStrategy.toPositioningStrategy(),
      psiType,
      this,
    )

  override fun <A> KtDiagnosticsContainer.diagnosticFactory1Compat(
    severity: Severity,
    positioningStrategy: DiagnosticPosition,
    psiType: KClass<*>,
  ): DiagnosticFactory1DelegateProvider<A> =
    DiagnosticFactory1DelegateProvider(
      severity,
      positioningStrategy.toPositioningStrategy(),
      psiType,
      this,
    )

  override fun <A, B> KtDiagnosticsContainer.diagnosticFactory2Compat(
    severity: Severity,
    positioningStrategy: DiagnosticPosition,
    psiType: KClass<*>,
  ): DiagnosticFactory2DelegateProvider<A, B> =
    DiagnosticFactory2DelegateProvider(
      severity,
      positioningStrategy.toPositioningStrategy(),
      psiType,
      this,
    )

  override fun DeclarationGenerationContext<*>.typeResolverCompat(): CompatTypeResolver? = null

  override fun createSupertypeGenerationExtension(
    session: FirSession,
    generator: FirSupertypeGenerator,
  ): FirSupertypeGenerationExtension = LegacySupertypeGenerationExtension(session, generator)

  override fun createTypeResolutionConfigurationCompat(
    scopes: Iterable<FirScope>,
    useSiteFile: FirFile?,
  ): TypeResolutionConfiguration =
    TypeResolutionConfiguration(scopes, emptyList(), useSiteFile = useSiteFile)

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
      is KtDiagnosticWithoutSource -> KtDiagnosticWithoutSource(message, severity, factory)
    }
  }

  override fun IrFile.clearTopLevelPluginFileMarkerCompat() {
    fileForTopLevelPluginDeclarations = false
  }

  override fun FirDeclarationStatus.copyWithOverrideCompat(
    isOverride: Boolean,
  ): FirDeclarationStatus = copy(isOverride = isOverride)

  override fun createCompilerConfigurationCompat(): CompilerConfiguration {
    return CompilerConfiguration()
  }

  override fun AbstractKtDiagnosticFactory.getEffectiveSeverityCompat(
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

  override fun KtSourcelessDiagnosticFactory.createCompat(
    message: String,
    location: CompilerMessageSourceLocation?,
    languageVersionSettings: LanguageVersionSettings,
  ): KtDiagnosticWithoutSource? {
    return create(message, languageVersionSettings)
  }

  override fun <A : Any> IrDiagnosticReporter.reportAt(
    declaration: IrDeclaration,
    factory: KtDiagnosticFactory1<A>,
    a: A,
  ) {
    at(declaration).report(factory, a)
  }

  override fun <A : Any> IrDiagnosticReporter.reportAt(
    element: IrElement,
    file: IrFile,
    factory: KtDiagnosticFactory1<A>,
    a: A,
  ) {
    at(element, file).report(factory, a)
  }

  context(_: CompilerPluginRegistrar)
  override fun CompilerPluginRegistrar.ExtensionStorage.registerFirExtensionCompat(
    extension: FirExtensionRegistrar,
  ) {
    FirExtensionRegistrarAdapter.registerExtension(extension)
  }

  context(_: CompilerPluginRegistrar)
  override fun CompilerPluginRegistrar.ExtensionStorage.registerIrExtensionCompat(
    extension: IrGenerationExtension,
  ) {
    IrGenerationExtension.registerExtension(extension)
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

  override fun FirValueParameterSymbol.defaultValueSourceCompat(): KtSourceElement? {
    return defaultValueSource
  }

  override fun KtSourceElement.fakeElementCompat(
    newKind: KtFakeSourceElementKind,
    startOffset: Int,
    endOffset: Int,
  ): KtSourceElement {
    return fakeElementNative(
      newKind,
      KtSourceElementOffsetStrategy.Custom.Initialized(startOffset, endOffset),
    )
  }

  override fun FirFunction.isNamedFunction(): Boolean {
    return this is FirSimpleFunction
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
    return buildSimpleFunction {
      resolvePhase = FirResolvePhase.BODY_RESOLVE
      moduleData = session.moduleData
      this.origin = origin

      source = owner.source?.fakeElementCompat(KtFakeSourceElementKind.PluginGenerated)

      val functionSymbol = FirNamedFunctionSymbol(callableId)
      symbol = functionSymbol
      name = callableId.callableName

      status =
        FirResolvedDeclarationStatusImpl(
          visibility,
          modality,
          Visibilities.Public.toEffectiveVisibility(owner, forClass = true),
        )

      dispatchReceiverType = owner.constructType()

      FunctionBuilderScopeImpl(this).body()

      // Must go after body() because type parameters are added there
      this.returnTypeRef = returnTypeProvider(typeParameters).toFirResolvedTypeRef()
    }
  }

  private class FunctionBuilderScopeImpl(private val builder: FirSimpleFunctionBuilder) :
    CompatContext.FunctionBuilderScope {
    override val symbol: FirNamedFunctionSymbol
      get() = builder.symbol

    override val typeParameters: MutableList<FirTypeParameter>
      get() = builder.typeParameters

    override val valueParameters: MutableList<FirValueParameter>
      get() = builder.valueParameters
  }

  override fun IrProperty.addBackingFieldCompat(builder: IrFieldBuilder.() -> Unit): IrField {
    return addBackingField(builder)
  }

  override fun createIrGeneratedDeclarationsRegistrar(
    pluginContext: IrPluginContext,
  ): IrGeneratedDeclarationsRegistrarCompat {
    return IrConstructorCallIrGeneratedDeclarationsRegistrarCompat(
      pluginContext.metadataDeclarationRegistrar,
    )
  }

  override fun IrBuilder.irAnnotationCompat(
    callee: IrConstructorSymbol,
    typeArguments: List<IrType>,
  ): IrConstructorCall {
    return irCallConstructor(callee, typeArguments)
  }

  override fun IrAnnotationContainer.addAnnotationCompat(annotation: IrConstructorCall) {
    replaceAnnotationsCompat(annotationsCompat() + annotation)
  }

  override fun IrAnnotationContainer.addAnnotationsCompat(annotations: List<IrConstructorCall>) {
    replaceAnnotationsCompat(annotationsCompat() + annotations)
  }

  override fun IrAnnotationContainer.annotationsCompat(): List<IrConstructorCall> {
    return annotations
  }

  override fun IrAnnotationContainer.replaceAnnotationsCompat(
    annotations: List<IrConstructorCall>,
  ) {
    (this as IrMutableAnnotationContainer).annotations = annotations
  }

  override fun IrPluginContext.finderForBuiltinsCompat(): CompatContext.DeclarationFinderCompat {
    return ReferenceApiDeclarationFinderCompat(this)
  }

  override fun IrElement.dumpKotlinLikeCompat(
    options: KotlinLikeDumpOptions,
    classNameTransformer: (context: IrDeclaration?, declaration: IrDeclarationWithName) -> String,
  ): String {
    return dumpKotlinLikeFallback(options, classNameTransformer)
  }

  override val pluginGeneratedSourceElementKind: KtFakeSourceElementKind
    get() = KtFakeSourceElementKind.PluginGenerated

  override fun IrPluginContext.finderForSourceCompat(
    fromFile: IrFile,
  ): CompatContext.DeclarationFinderCompat {
    return ReferenceApiDeclarationFinderCompat(this)
  }

  override fun <T : FirElement> FirExpression.evaluateAsCompat(
    session: FirSession,
    tKlass: KClass<T>,
  ): T? {
    @Suppress("UNCHECKED_CAST") @OptIn(PrivateConstantEvaluatorAPI::class, PrivateForInline::class)
    return FirExpressionEvaluator.evaluateExpression(this, session)?.result as? T
  }

  override fun FirAnnotationContainer.getDeprecationsProviderCompat(
    session: FirSession,
  ): DeprecationsProvider? {
    return getDeprecationsProvider(session)
  }

  override fun FirAnnotation.getBooleanArgumentCompat(
    name: Name,
    session: FirSession,
  ): Boolean? {
    return getBooleanArgument(name, session)
  }

  override fun FirAnnotation.getStringArgumentCompat(
    name: Name,
    session: FirSession,
  ): String? {
    return getStringArgument(name, session)
  }

  override fun buildValueParameterCopyCompat(
    original: FirValueParameter,
    init: FirValueParameterBuilder.() -> Unit,
  ): FirValueParameter {
    return buildValueParameterCopy(original, init)
  }

  override fun CompilerConfiguration.messageCollectorCompat(): MessageCollector {
    // Do not fall back to PrintingMessageCollector here. It (and MessageRenderer) are CLI-only
    // classes that IDE kotlinc distributions don't ship, so referencing them throws
    // NoClassDefFoundError when the IDE's KtCompilerPluginsCache loads Metro's registrar and
    // no collector is configured (the IDE never configures one).
    return get(CommonConfigurationKeys.MESSAGE_COLLECTOR_KEY) ?: SystemErrMessageCollector()
  }

  override fun buildResolvedQualifierCompat(
    classId: ClassId,
    classSymbol: FirClassLikeSymbol<*>,
    classType: ConeKotlinType,
  ): FirResolvedQualifier {
    return buildResolvedQualifier {
      packageFqName = classId.packageFqName
      relativeClassFqName = classId.relativeClassName
      symbol = classSymbol
      resolvedToCompanionObject = false
      isFullyQualified = true
      coneTypeOrNull = classType
    }
  }

  override fun IrModuleFragment.createEmptyExternalPackageFragmentCompat(
    packageName: String,
  ): IrPackageFragment {
    return createEmptyExternalPackageFragmentNative(descriptor, FqName(packageName))
  }

  override fun IrConstructorCall.getAnnotationArgumentCompat(name: Name): IrExpression? {
    return getValueArgumentNative(name)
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

  override fun IrFunction.copyParametersFromCompat(
    source: IrFunction,
    substitution: Map<IrTypeParameterSymbol, IrType>,
  ) {
    if (substitution.isEmpty()) {
      copyParametersFrom(source)
    } else {
      copyParametersFrom(source, substitution)
    }
  }

  override fun IrValueParameter.copyToCompat(owner: IrFunction, type: IrType?): IrValueParameter {
    return if (type == null) {
      copyTo(owner)
    } else {
      copyTo(owner, type = type)
    }
  }

  override fun IrElement.deepCopyWithSymbolsCompat(
    initialParent: IrDeclarationParent?,
    remapper: TypeRemapper?,
  ): IrElement {
    if (remapper == null) {
      return deepCopyWithSymbols(initialParent)
    }

    return deepCopyWithSymbols(initialParent) { remapper }
  }

  override fun resolveTypeCompat(
    session: FirSession,
    typeRef: FirTypeRef,
    configuration: TypeResolutionConfiguration,
  ): ConeKotlinType {
    return session.typeResolver
      .resolveType(
        typeRef = typeRef,
        configuration = configuration,
        areBareTypesAllowed = true,
        isOperandOfIsOperator = false,
        resolveDeprecations = false,
        supertypeSupplier = SupertypeSupplier.Default,
        expandTypeAliases = false,
      )
      .type
  }

  context(_: DiagnosticContext)
  override fun DiagnosticReporter.reportOnCompat(
    element: AbstractKtSourceElement?,
    factory: KtDiagnosticFactory0,
  ) {
    reportOn(element, factory)
  }

  context(_: DiagnosticContext)
  override fun <A : Any> DiagnosticReporter.reportOnCompat(
    element: AbstractKtSourceElement?,
    factory: KtDiagnosticFactory1<A>,
    a: A,
  ) {
    reportOn(element, factory, a)
  }

  context(_: DiagnosticContext)
  override fun <A : Any, B : Any> DiagnosticReporter.reportOnCompat(
    element: AbstractKtSourceElement?,
    factory: KtDiagnosticFactory2<A, B>,
    a: A,
    b: B,
  ) {
    reportOn(element, factory, a, b)
  }

  // Copied from CheckerUtils.kt
  override fun IrPackageFragment.canSeeInternalsOfCompat(other: IrPackageFragment): Boolean {
    if (other.symbol is DescriptorlessExternalPackageFragmentSymbol) {
      // When compiling JS stdlib, intrinsic declarations are moved to a special module that doesn't
      // have a descriptor.
      // This happens after deserialization but before executing any lowerings, including IR
      // validating lowering
      // See MoveBodilessDeclarationsToSeparatePlaceLowering
      return this is IrFile && module.name.asString() == "<$KOTLIN_JS_STDLIB_NAME>"
    }

    return moduleDescriptor.shouldSeeInternalsOf(other.moduleDescriptor)
  }

  override fun IrModuleFragment.createFileCompat(
    fileEntry: IrFileEntry,
    packageName: FqName,
  ): IrFile {
    return IrFileImpl(fileEntry, EmptyPackageFragmentDescriptor(descriptor, packageName), this)
  }

  public class Factory : CompatContext.Factory {
    override val minVersion: String = "2.3.0"

    override fun create(): CompatContext = CompatContextImpl()
  }

  private class ReferenceApiDeclarationFinderCompat(private val context: IrPluginContext) :
    CompatContext.DeclarationFinderCompat {
    override fun findClass(classId: ClassId): IrClassSymbol? {
      return context.referenceClass(classId)
    }

    override fun findClassifier(classId: ClassId): IrSymbol? {
      return context.referenceClass(classId)
    }

    override fun findConstructors(classId: ClassId): Collection<IrConstructorSymbol> {
      return context.referenceConstructors(classId)
    }

    override fun findFunctions(callableId: CallableId): Collection<IrSimpleFunctionSymbol> {
      return context.referenceFunctions(callableId)
    }

    override fun findProperties(callableId: CallableId): Collection<IrPropertySymbol> {
      return context.referenceProperties(callableId)
    }
  }
}

/**
 * Adapts a [FirSupertypeGenerator] to the `TypeResolveService` callbacks of Kotlin's
 * [FirSupertypeGenerationExtension]. It's open so compat modules for newer Kotlin versions can add
 * the callbacks those versions use.
 */
public open class LegacySupertypeGenerationExtension(
  session: FirSession,
  private val generator: FirSupertypeGenerator,
) : FirSupertypeGenerationExtension(session) {
  // Forward registerPredicates to the generator so its predicates actually get registered. Without
  // this, predicate-based provider lookups inside the generator return empty.
  override fun FirDeclarationPredicateRegistrar.registerPredicates() {
    with(generator) { registerPredicates() }
  }

  override fun needTransformSupertypes(declaration: FirClassLikeDeclaration): Boolean =
    generator.needTransformSupertypes(declaration)

  override fun computeAdditionalSupertypes(
    classLikeDeclaration: FirClassLikeDeclaration,
    resolvedSupertypes: List<FirResolvedTypeRef>,
    typeResolver: TypeResolveService,
  ): List<ConeKotlinType> =
    generator.computeAdditionalSupertypes(
      classLikeDeclaration,
      resolvedSupertypes,
      CompatTypeResolver(typeResolver::resolveUserType),
    )

  // KT-68133 leaves no replacement for classes generated by independently registered plugins.
  @ExperimentalSupertypesGenerationApi
  override fun computeAdditionalSupertypesForGeneratedNestedClass(
    klass: FirRegularClass,
    typeResolver: TypeResolveService,
  ): List<ConeKotlinType> {
    if (!generator.needsGeneratedClassBridge(klass)) {
      return emptyList()
    }

    return generator.computeAdditionalSupertypes(
      klass,
      klass.superTypeRefs.filterIsInstance<FirResolvedTypeRef>(),
      CompatTypeResolver(typeResolver::resolveUserType),
    )
  }
}

private fun DiagnosticPosition.toPositioningStrategy(): AbstractSourceElementPositioningStrategy =
  when (this) {
    DiagnosticPosition.ABSTRACT_MODIFIER -> SourceElementPositioningStrategies.ABSTRACT_MODIFIER
    DiagnosticPosition.DECLARATION_RETURN_TYPE ->
      SourceElementPositioningStrategies.DECLARATION_RETURN_TYPE
    DiagnosticPosition.DEFAULT -> SourceElementPositioningStrategies.DEFAULT
    DiagnosticPosition.INLINE_FUN_MODIFIER -> SourceElementPositioningStrategies.INLINE_FUN_MODIFIER
    DiagnosticPosition.INNER_MODIFIER -> SourceElementPositioningStrategies.INNER_MODIFIER
    DiagnosticPosition.MODALITY_MODIFIER -> SourceElementPositioningStrategies.MODALITY_MODIFIER
    DiagnosticPosition.NAME_IDENTIFIER -> SourceElementPositioningStrategies.NAME_IDENTIFIER
    DiagnosticPosition.OVERRIDE_MODIFIER -> SourceElementPositioningStrategies.OVERRIDE_MODIFIER
    DiagnosticPosition.PARAMETER_VARARG_MODIFIER ->
      SourceElementPositioningStrategies.PARAMETER_VARARG_MODIFIER
    DiagnosticPosition.TYPE_PARAMETERS_LIST ->
      SourceElementPositioningStrategies.TYPE_PARAMETERS_LIST
    DiagnosticPosition.VAL_OR_VAR_NODE -> SourceElementPositioningStrategies.VAL_OR_VAR_NODE
    DiagnosticPosition.VISIBILITY_MODIFIER -> SourceElementPositioningStrategies.VISIBILITY_MODIFIER
  }
