// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.compat.k2520_dev_8861

import dev.zacsweers.metro.compiler.compat.CompatContext
import dev.zacsweers.metro.compiler.compat.CompatTypeResolver
import dev.zacsweers.metro.compiler.compat.DiagnosticPosition
import dev.zacsweers.metro.compiler.compat.FirSupertypeGenerator
import dev.zacsweers.metro.compiler.compat.IrGeneratedDeclarationsRegistrarCompat
import dev.zacsweers.metro.compiler.compat.k230.LegacySupertypeGenerationExtension
import dev.zacsweers.metro.compiler.compat.k2320.buildMemberFunctionWithStatus
import dev.zacsweers.metro.compiler.compat.k250.CompatContextImpl as DelegateType
import dev.zacsweers.metro.compiler.compat.k250_dev_7307.CompatContextImpl as CompanionBlockCompat
import kotlin.reflect.KClass
import org.jetbrains.kotlin.AbstractKtSourceElement
import org.jetbrains.kotlin.GeneratedDeclarationKey
import org.jetbrains.kotlin.backend.common.extensions.IrPluginContext
import org.jetbrains.kotlin.descriptors.EffectiveVisibility
import org.jetbrains.kotlin.descriptors.Modality
import org.jetbrains.kotlin.descriptors.Visibilities
import org.jetbrains.kotlin.descriptors.Visibility
import org.jetbrains.kotlin.diagnostics.DiagnosticContext
import org.jetbrains.kotlin.diagnostics.DiagnosticFactory0DelegateProvider
import org.jetbrains.kotlin.diagnostics.DiagnosticFactory1DelegateProvider
import org.jetbrains.kotlin.diagnostics.DiagnosticFactory2DelegateProvider
import org.jetbrains.kotlin.diagnostics.DiagnosticReporter
import org.jetbrains.kotlin.diagnostics.KtDiagnostic
import org.jetbrains.kotlin.diagnostics.KtDiagnosticFactory0
import org.jetbrains.kotlin.diagnostics.KtDiagnosticFactory1
import org.jetbrains.kotlin.diagnostics.KtDiagnosticFactory2
import org.jetbrains.kotlin.diagnostics.KtDiagnosticWithParameters1
import org.jetbrains.kotlin.diagnostics.KtDiagnosticWithParameters2
import org.jetbrains.kotlin.diagnostics.KtDiagnosticWithParameters3
import org.jetbrains.kotlin.diagnostics.KtDiagnosticWithParameters4
import org.jetbrains.kotlin.diagnostics.KtDiagnosticWithParameters5
import org.jetbrains.kotlin.diagnostics.KtDiagnosticWithoutSource
import org.jetbrains.kotlin.diagnostics.KtDiagnosticsContainer
import org.jetbrains.kotlin.diagnostics.KtSimpleDiagnostic
import org.jetbrains.kotlin.diagnostics.PositioningStrategyKinds
import org.jetbrains.kotlin.diagnostics.Severity
import org.jetbrains.kotlin.diagnostics.reportOn
import org.jetbrains.kotlin.fir.FirSession
import org.jetbrains.kotlin.fir.containingClassForStaticMemberAttr
import org.jetbrains.kotlin.fir.copy
import org.jetbrains.kotlin.fir.declarations.FirCallableDeclarationStatus
import org.jetbrains.kotlin.fir.declarations.FirClassLikeDeclaration
import org.jetbrains.kotlin.fir.declarations.FirDeclarationOrigin
import org.jetbrains.kotlin.fir.declarations.FirDeclarationStatus
import org.jetbrains.kotlin.fir.declarations.FirFile
import org.jetbrains.kotlin.fir.declarations.FirFunction
import org.jetbrains.kotlin.fir.declarations.FirNamedFunction
import org.jetbrains.kotlin.fir.declarations.FirTypeParameterRef
import org.jetbrains.kotlin.fir.declarations.builder.buildNamedFunctionCopy
import org.jetbrains.kotlin.fir.declarations.impl.FirCallableDeclarationStatusImpl
import org.jetbrains.kotlin.fir.declarations.impl.FirResolvedCallableDeclarationStatusImpl
import org.jetbrains.kotlin.fir.extensions.CompanionObjectGenerationContext
import org.jetbrains.kotlin.fir.extensions.DeclarationGenerationContext
import org.jetbrains.kotlin.fir.extensions.FirDeclarationGenerationExtension
import org.jetbrains.kotlin.fir.extensions.FirSupertypeGenerationExtension
import org.jetbrains.kotlin.fir.extensions.PluginTypeResolver
import org.jetbrains.kotlin.fir.extensions.predicate.DeclarationType
import org.jetbrains.kotlin.fir.extensions.predicate.LookupPredicate
import org.jetbrains.kotlin.fir.extensions.predicate.LookupPredicate.BuilderContext.matching
import org.jetbrains.kotlin.fir.extensions.predicate.LookupPredicate.BuilderContext.or
import org.jetbrains.kotlin.fir.plugin.ClassBuildingContext
import org.jetbrains.kotlin.fir.plugin.SimpleFunctionBuildingContext
import org.jetbrains.kotlin.fir.resolve.SupertypeSupplier
import org.jetbrains.kotlin.fir.resolve.TypeResolutionConfiguration
import org.jetbrains.kotlin.fir.resolve.typeResolver
import org.jetbrains.kotlin.fir.scopes.FirScope
import org.jetbrains.kotlin.fir.symbols.impl.FirCallableSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirClassLikeSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirClassSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirRegularClassSymbol
import org.jetbrains.kotlin.fir.toEffectiveVisibility
import org.jetbrains.kotlin.fir.types.ConeKotlinType
import org.jetbrains.kotlin.fir.types.FirResolvedTypeRef
import org.jetbrains.kotlin.fir.types.FirTypeRef
import org.jetbrains.kotlin.ir.IrElement
import org.jetbrains.kotlin.ir.IrFileEntry
import org.jetbrains.kotlin.ir.declarations.IrDeclarationParent
import org.jetbrains.kotlin.ir.declarations.IrExternalPackageFragment
import org.jetbrains.kotlin.ir.declarations.IrFile
import org.jetbrains.kotlin.ir.declarations.IrFunction
import org.jetbrains.kotlin.ir.declarations.IrModuleFragment
import org.jetbrains.kotlin.ir.declarations.IrPackageFragment
import org.jetbrains.kotlin.ir.declarations.IrValueParameter
import org.jetbrains.kotlin.ir.declarations.impl.IrFileImpl
import org.jetbrains.kotlin.ir.symbols.IrTypeParameterSymbol
import org.jetbrains.kotlin.ir.symbols.impl.IrFileSymbolImpl
import org.jetbrains.kotlin.ir.types.IrType
import org.jetbrains.kotlin.ir.types.classifierOrNull
import org.jetbrains.kotlin.ir.util.TypeRemapper
import org.jetbrains.kotlin.ir.util.canSeeInternalsOf
import org.jetbrains.kotlin.ir.util.copyParametersFrom
import org.jetbrains.kotlin.ir.util.copyTo
import org.jetbrains.kotlin.ir.util.deepCopyWithSymbols
import org.jetbrains.kotlin.library.KOTLIN_JS_STDLIB_NAME
import org.jetbrains.kotlin.name.CallableId
import org.jetbrains.kotlin.name.FqName

/**
 * Adapts FIR predicates and declaration statuses, diagnostics, type resolution, and IR file and
 * module APIs to Kotlin 2.5.20-dev-8861.
 *
 * Some overrides repeat an older adapter's source. Each adapter is compiled against its own Kotlin
 * version, so the same source links to that version's signatures.
 */
public class CompatContextImpl : CompatContext by DelegateType() {
  override fun matchingClasses(predicate: LookupPredicate): LookupPredicate =
    predicate.matching(DeclarationType.CLASS)

  override fun matchingTopLevelFunctions(predicate: LookupPredicate): LookupPredicate =
    predicate.matching(DeclarationType.TOP_LEVEL_FUNCTION)

  override fun matchingClassesOrTopLevelFunctions(predicate: LookupPredicate): LookupPredicate =
    matchingClasses(predicate) or matchingTopLevelFunctions(predicate)

  override val supportsSharedCompanions: Boolean = true

  override fun sharedCompanionGenerator(
    key: GeneratedDeclarationKey,
    needsCompanion: (FirSession, FirRegularClassSymbol) -> Boolean,
  ): FirDeclarationGenerationExtension.Factory {
    return FirDeclarationGenerationExtension.Factory { session ->
      object : FirDeclarationGenerationExtension(session) {
        override fun needsCompanionObject(
          classSymbol: FirRegularClassSymbol,
          context: CompanionObjectGenerationContext,
        ): GeneratedDeclarationKey? {
          return if (needsCompanion(session, classSymbol)) {
            key
          } else {
            null
          }
        }
      }
    }
  }

  override val FirDeclarationOrigin.sharedCompanionKeys: Set<GeneratedDeclarationKey>
    get() = (this as? FirDeclarationOrigin.Plugin.SharedCompanion)?.keys.orEmpty()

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

  // Kotlin 2.5.20's positioning kinds change the signatures of the diagnostic copy methods.
  override fun KtDiagnostic.withSeverityCompat(severity: Severity): KtDiagnostic {
    return when (this) {
      is KtSimpleDiagnostic -> copy(severity = severity)
      is KtDiagnosticWithParameters1<*> -> copy(severity = severity)
      is KtDiagnosticWithParameters2<*, *> -> copy(severity = severity)
      is KtDiagnosticWithParameters3<*, *, *> -> copy(severity = severity)
      is KtDiagnosticWithParameters4<*, *, *, *> -> copy(severity = severity)
      is KtDiagnosticWithParameters5<*, *, *, *, *> -> copy(severity = severity)
      is KtDiagnosticWithoutSource ->
        KtDiagnosticWithoutSource(message, location, severity, factory, context)
    }
  }

  override fun KtDiagnosticsContainer.diagnosticFactory0Compat(
    severity: Severity,
    positioningStrategy: DiagnosticPosition,
    psiType: KClass<*>,
  ): DiagnosticFactory0DelegateProvider =
    DiagnosticFactory0DelegateProvider(severity, positioningStrategy.toKind(), this)

  override fun <A> KtDiagnosticsContainer.diagnosticFactory1Compat(
    severity: Severity,
    positioningStrategy: DiagnosticPosition,
    psiType: KClass<*>,
  ): DiagnosticFactory1DelegateProvider<A> =
    DiagnosticFactory1DelegateProvider(severity, positioningStrategy.toKind(), this)

  override fun <A, B> KtDiagnosticsContainer.diagnosticFactory2Compat(
    severity: Severity,
    positioningStrategy: DiagnosticPosition,
    psiType: KClass<*>,
  ): DiagnosticFactory2DelegateProvider<A, B> =
    DiagnosticFactory2DelegateProvider(severity, positioningStrategy.toKind(), this)

  override fun FirDeclarationStatus.copyWithOverrideCompat(
    isOverride: Boolean,
  ): FirDeclarationStatus {
    require(this is FirCallableDeclarationStatus)
    return copy(isOverride = isOverride)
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
        FirResolvedCallableDeclarationStatusImpl(
          visibility,
          modality,
          Visibilities.Public.toEffectiveVisibility(owner, forClass = true),
        )
    }
  }

  override fun FirFunction.markAsCompanionBlockMemberCompat(owner: FirClassSymbol<*>): FirFunction {
    // FIR sets the dispatch receiver type when it builds a declaration, so build a receiverless
    // copy.
    val function = this as FirNamedFunction
    return buildNamedFunctionCopy(function) {
        symbol = function.symbol
        dispatchReceiverType = null
        // The copy shares the original's status object. The original is discarded after this.
        (status as FirCallableDeclarationStatusImpl).isStatic = true
      }
      .also { it.containingClassForStaticMemberAttr = owner.toLookupTag() }
  }

  override fun createIrGeneratedDeclarationsRegistrar(
    pluginContext: IrPluginContext,
  ): IrGeneratedDeclarationsRegistrarCompat {
    return CompanionBlockCompat().createRegistrar(pluginContext) { function, isOperator ->
      val status = function.status as FirCallableDeclarationStatusImpl
      status.isStatic = true
      // Keep `operator` so a receiverless `invoke()` creator still supports `AppGraph()` calls.
      status.isOperator = isOperator
    }
  }

  override fun IrFunction.copyParametersFromCompat(
    source: IrFunction,
    substitution: Map<IrTypeParameterSymbol, IrType>,
  ) {
    if (substitution.isEmpty()) {
      copyParametersFrom(source)
    } else {
      val parameters =
        substitution.entries.associate { (original, copied) ->
          original.owner to (copied.classifierOrNull as IrTypeParameterSymbol).owner
        }
      copyParametersFrom(source, parameters)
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

  override fun DeclarationGenerationContext<*>.typeResolverCompat(): CompatTypeResolver? =
    typeResolver?.let {
      CompatTypeResolver(it::resolveUserType)
    }

  override fun createSupertypeGenerationExtension(
    session: FirSession,
    generator: FirSupertypeGenerator,
  ): FirSupertypeGenerationExtension =
    object : LegacySupertypeGenerationExtension(session, generator) {
      override fun computeAdditionalSupertypes(
        classLikeDeclaration: FirClassLikeDeclaration,
        resolvedSupertypes: List<FirResolvedTypeRef>,
        typeResolver: PluginTypeResolver,
      ): List<ConeKotlinType> =
        generator.computeAdditionalSupertypes(
          classLikeDeclaration,
          resolvedSupertypes,
          CompatTypeResolver(typeResolver::resolveUserType),
        )
    }

  override fun createTypeResolutionConfigurationCompat(
    scopes: Iterable<FirScope>,
    useSiteFile: FirFile?,
  ): TypeResolutionConfiguration =
    TypeResolutionConfiguration(scopes, emptyList(), useSiteFile = useSiteFile)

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
    val isJsStdlib = module.name.asString() == "<$KOTLIN_JS_STDLIB_NAME>"
    if (other is IrExternalPackageFragment && isJsStdlib) {
      // When compiling JS stdlib, intrinsic declarations are moved to a special module.
      // This happens after deserialization but before executing any lowerings, including IR
      // validating lowering.
      // See MoveBodilessDeclarationsToSeparatePlaceLowering.
      return true
    }

    return module.canSeeInternalsOf(other.module)
  }

  override fun IrModuleFragment.createFileCompat(
    fileEntry: IrFileEntry,
    packageName: FqName,
  ): IrFile {
    return IrFileImpl(fileEntry, IrFileSymbolImpl(), packageName, this)
  }

  public class Factory : CompatContext.Factory {
    override val minVersion: String = "2.5.20-dev-8861"

    override fun create(): CompatContext = CompatContextImpl()
  }
}

private fun DiagnosticPosition.toKind() =
  when (this) {
    DiagnosticPosition.ABSTRACT_MODIFIER -> PositioningStrategyKinds.ABSTRACT_MODIFIER
    DiagnosticPosition.DECLARATION_RETURN_TYPE -> PositioningStrategyKinds.DECLARATION_RETURN_TYPE
    DiagnosticPosition.DEFAULT -> PositioningStrategyKinds.DEFAULT
    DiagnosticPosition.INLINE_FUN_MODIFIER -> PositioningStrategyKinds.INLINE_FUN_MODIFIER
    DiagnosticPosition.INNER_MODIFIER -> PositioningStrategyKinds.INNER_MODIFIER
    DiagnosticPosition.MODALITY_MODIFIER -> PositioningStrategyKinds.MODALITY_MODIFIER
    DiagnosticPosition.NAME_IDENTIFIER -> PositioningStrategyKinds.NAME_IDENTIFIER
    DiagnosticPosition.OVERRIDE_MODIFIER -> PositioningStrategyKinds.OVERRIDE_MODIFIER
    DiagnosticPosition.PARAMETER_VARARG_MODIFIER ->
      PositioningStrategyKinds.PARAMETER_VARARG_MODIFIER
    DiagnosticPosition.TYPE_PARAMETERS_LIST -> PositioningStrategyKinds.TYPE_PARAMETERS_LIST
    DiagnosticPosition.VAL_OR_VAR_NODE -> PositioningStrategyKinds.VAL_OR_VAR_NODE
    DiagnosticPosition.VISIBILITY_MODIFIER -> PositioningStrategyKinds.VISIBILITY_MODIFIER
  }
