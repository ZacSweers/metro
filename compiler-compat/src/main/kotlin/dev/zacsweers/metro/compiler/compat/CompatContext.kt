// Copyright (C) 2025 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.compat

import java.util.ServiceLoader
import kotlin.reflect.KClass
import org.jetbrains.kotlin.GeneratedDeclarationKey
import org.jetbrains.kotlin.KtFakeSourceElementKind
import org.jetbrains.kotlin.KtSourceElement
import org.jetbrains.kotlin.KtSourceElementOffsetStrategy
import org.jetbrains.kotlin.backend.common.extensions.DeclarationFinder
import org.jetbrains.kotlin.backend.common.extensions.IrGeneratedDeclarationsRegistrar
import org.jetbrains.kotlin.backend.common.extensions.IrGenerationExtension
import org.jetbrains.kotlin.backend.common.extensions.IrPluginContext
import org.jetbrains.kotlin.cli.common.messages.CompilerMessageSeverity
import org.jetbrains.kotlin.cli.common.messages.CompilerMessageSourceLocation
import org.jetbrains.kotlin.cli.common.messages.MessageCollector
import org.jetbrains.kotlin.compiler.plugin.CompilerPluginRegistrar
import org.jetbrains.kotlin.compiler.plugin.devkit.fakeElementCompat
import org.jetbrains.kotlin.compiler.plugin.devkit.finderForBuiltins
import org.jetbrains.kotlin.compiler.plugin.devkit.finderForSource
import org.jetbrains.kotlin.compiler.plugin.devkit.matchingCompat
import org.jetbrains.kotlin.compiler.plugin.devkit.pluginGeneratedSourceElementKind
import org.jetbrains.kotlin.compiler.plugin.devkit.symbolCompat
import org.jetbrains.kotlin.compiler.plugin.devkit.typeResolverCompat
import org.jetbrains.kotlin.config.CommonConfigurationKeys
import org.jetbrains.kotlin.config.CompilerConfiguration
import org.jetbrains.kotlin.config.LanguageFeature
import org.jetbrains.kotlin.config.LanguageVersionSettings
import org.jetbrains.kotlin.config.MessageCollectorAccess
import org.jetbrains.kotlin.descriptors.Modality
import org.jetbrains.kotlin.descriptors.Visibilities
import org.jetbrains.kotlin.descriptors.Visibility
import org.jetbrains.kotlin.diagnostics.AbstractKtDiagnosticFactory
import org.jetbrains.kotlin.diagnostics.AbstractSourceElementPositioningStrategy
import org.jetbrains.kotlin.diagnostics.DiagnosticFactory0DelegateProvider
import org.jetbrains.kotlin.diagnostics.DiagnosticFactory1DelegateProvider
import org.jetbrains.kotlin.diagnostics.DiagnosticFactory2DelegateProvider
import org.jetbrains.kotlin.diagnostics.KtDiagnostic
import org.jetbrains.kotlin.diagnostics.KtDiagnosticFactory1
import org.jetbrains.kotlin.diagnostics.KtDiagnosticWithoutSource
import org.jetbrains.kotlin.diagnostics.KtDiagnosticsContainer
import org.jetbrains.kotlin.diagnostics.KtSourcelessDiagnosticFactory
import org.jetbrains.kotlin.diagnostics.Severity
import org.jetbrains.kotlin.fir.FirAnnotationContainer
import org.jetbrains.kotlin.fir.FirElement
import org.jetbrains.kotlin.fir.FirSession
import org.jetbrains.kotlin.fir.copy
import org.jetbrains.kotlin.fir.declarations.DeprecationsProvider
import org.jetbrains.kotlin.fir.declarations.FirCallableDeclaration
import org.jetbrains.kotlin.fir.declarations.FirClassLikeDeclaration
import org.jetbrains.kotlin.fir.declarations.FirDeclarationOrigin
import org.jetbrains.kotlin.fir.declarations.FirDeclarationStatus
import org.jetbrains.kotlin.fir.declarations.FirFile
import org.jetbrains.kotlin.fir.declarations.FirFunction
import org.jetbrains.kotlin.fir.declarations.FirNamedFunction
import org.jetbrains.kotlin.fir.declarations.FirResolvePhase
import org.jetbrains.kotlin.fir.declarations.FirTypeParameter
import org.jetbrains.kotlin.fir.declarations.FirTypeParameterRef
import org.jetbrains.kotlin.fir.declarations.FirValueParameter
import org.jetbrains.kotlin.fir.declarations.builder.FirNamedFunctionBuilder
import org.jetbrains.kotlin.fir.declarations.builder.FirValueParameterBuilder
import org.jetbrains.kotlin.fir.declarations.builder.buildNamedFunction
import org.jetbrains.kotlin.fir.declarations.builder.buildValueParameterCopy
import org.jetbrains.kotlin.fir.declarations.getBooleanArgument
import org.jetbrains.kotlin.fir.declarations.getDeprecationsProvider
import org.jetbrains.kotlin.fir.declarations.getStringArgument
import org.jetbrains.kotlin.fir.declarations.impl.FirResolvedDeclarationStatusImpl
import org.jetbrains.kotlin.fir.expressions.FirAnnotation
import org.jetbrains.kotlin.fir.expressions.FirExpression
import org.jetbrains.kotlin.fir.expressions.FirResolvedQualifier
import org.jetbrains.kotlin.fir.expressions.builder.FirResolvedQualifierBuilder
import org.jetbrains.kotlin.fir.expressions.builder.buildResolvedQualifier
import org.jetbrains.kotlin.fir.extensions.DeclarationGenerationContext
import org.jetbrains.kotlin.fir.extensions.ExperimentalTopLevelDeclarationsGenerationApi
import org.jetbrains.kotlin.fir.extensions.FirDeclarationGenerationExtension
import org.jetbrains.kotlin.fir.extensions.FirExtension
import org.jetbrains.kotlin.fir.extensions.FirExtensionRegistrar
import org.jetbrains.kotlin.fir.extensions.FirExtensionRegistrarAdapter
import org.jetbrains.kotlin.fir.extensions.FirSupertypeGenerationExtension
import org.jetbrains.kotlin.fir.extensions.PluginTypeResolver
import org.jetbrains.kotlin.fir.extensions.predicate.LookupPredicate
import org.jetbrains.kotlin.fir.extensions.predicate.LookupPredicate.BuilderContext.or
import org.jetbrains.kotlin.fir.moduleData
import org.jetbrains.kotlin.fir.plugin.SimpleFunctionBuildingContext
import org.jetbrains.kotlin.fir.plugin.createMemberFunction as createMemberFunctionNative
import org.jetbrains.kotlin.fir.plugin.createTopLevelFunction as createTopLevelFunctionNative
import org.jetbrains.kotlin.fir.resolve.TypeResolutionConfiguration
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
import org.jetbrains.kotlin.fir.types.constructType
import org.jetbrains.kotlin.fir.withSession
import org.jetbrains.kotlin.ir.IrDiagnosticReporter
import org.jetbrains.kotlin.ir.IrElement
import org.jetbrains.kotlin.ir.builders.IrBuilder
import org.jetbrains.kotlin.ir.builders.declarations.IrFieldBuilder
import org.jetbrains.kotlin.ir.builders.declarations.addBackingField
import org.jetbrains.kotlin.ir.builders.irAnnotation
import org.jetbrains.kotlin.ir.declarations.IrAnnotationContainer
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.declarations.IrDeclaration
import org.jetbrains.kotlin.ir.declarations.IrDeclarationWithName
import org.jetbrains.kotlin.ir.declarations.IrField
import org.jetbrains.kotlin.ir.declarations.IrFile
import org.jetbrains.kotlin.ir.declarations.IrModuleFragment
import org.jetbrains.kotlin.ir.declarations.IrMutableAnnotationContainer
import org.jetbrains.kotlin.ir.declarations.IrPackageFragment
import org.jetbrains.kotlin.ir.declarations.IrProperty
import org.jetbrains.kotlin.ir.expressions.IrAnnotation
import org.jetbrains.kotlin.ir.expressions.IrConstructorCall
import org.jetbrains.kotlin.ir.expressions.IrExpression
import org.jetbrains.kotlin.ir.symbols.IrConstructorSymbol
import org.jetbrains.kotlin.ir.types.IrType
import org.jetbrains.kotlin.ir.util.KotlinLikeDumpOptions
import org.jetbrains.kotlin.ir.util.file
import org.jetbrains.kotlin.name.CallableId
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

public interface CompatContext {

  /**
   * Limits [predicate] to classes. Kotlin versions before 2.5.20-dev-6103 can't filter lookups by
   * declaration kind, so they return [predicate] unchanged.
   */
  public fun matchingClasses(predicate: LookupPredicate): LookupPredicate =
    context(LookupPredicate.BuilderContext) { predicate.matchingCompat(CLASS) }

  /** Limits [predicate] to top-level functions. Older Kotlin versions return it unchanged. */
  public fun matchingTopLevelFunctions(predicate: LookupPredicate): LookupPredicate =
    context(LookupPredicate.BuilderContext) { predicate.matchingCompat(TOP_LEVEL_FUNCTION) }

  /**
   * Limits [predicate] to classes and top-level functions. Older Kotlin versions return it
   * unchanged.
   */
  public fun matchingClassesOrTopLevelFunctions(predicate: LookupPredicate): LookupPredicate =
    matchingClasses(predicate) or matchingTopLevelFunctions(predicate)

  /** Reads the FIR type parameter across lookup tag ABI changes. */
  public fun typeParameterSymbol(type: ConeTypeParameterType): FirTypeParameterSymbol =
    type.lookupTag.symbolCompat

  public fun KtDiagnosticsContainer.diagnosticFactory0Compat(
    severity: Severity,
    positioningStrategy: AbstractSourceElementPositioningStrategy,
    psiType: KClass<*>,
  ): DiagnosticFactory0DelegateProvider =
    DiagnosticFactory0DelegateProvider(severity, positioningStrategy, this)

  public fun <A> KtDiagnosticsContainer.diagnosticFactory1Compat(
    severity: Severity,
    positioningStrategy: AbstractSourceElementPositioningStrategy,
    psiType: KClass<*>,
  ): DiagnosticFactory1DelegateProvider<A> =
    DiagnosticFactory1DelegateProvider(severity, positioningStrategy, this)

  public fun <A, B> KtDiagnosticsContainer.diagnosticFactory2Compat(
    severity: Severity,
    positioningStrategy: AbstractSourceElementPositioningStrategy,
    psiType: KClass<*>,
  ): DiagnosticFactory2DelegateProvider<A, B> =
    DiagnosticFactory2DelegateProvider(severity, positioningStrategy, this)

  /**
   * Returns Kotlin's type resolver for this generation callback's owner. Returns null if Kotlin
   * doesn't supply one.
   */
  public fun DeclarationGenerationContext<*>.typeResolverCompat(): CompatTypeResolver? =
    typeResolverCompat

  /** Adapts [generator] to this Kotlin version's [FirSupertypeGenerationExtension] callbacks. */
  public fun createSupertypeGenerationExtension(
    session: FirSession,
    generator: FirSupertypeGenerator,
  ): FirSupertypeGenerationExtension = generator

  /** Creates a file type-resolution configuration across Kotlin constructor signature changes. */
  public fun createTypeResolutionConfigurationCompat(
    scopes: Iterable<FirScope>,
    useSiteFile: FirFile?,
  ): TypeResolutionConfiguration =
    TypeResolutionConfiguration(scopes, emptyList(), useSiteFile = useSiteFile)

  public companion object Companion {
    private fun loadFactories(): Sequence<Factory> {
      return ServiceLoader.load(Factory::class.java, Factory::class.java.classLoader).asSequence()
    }

    /**
     * Load [factories][Factory] and pick the highest compatible version (by [Factory.minVersion]).
     *
     * `dev` track versions are special-cased to avoid issues with divergent release tracks.
     *
     * When the current version is a dev build:
     * 1. First, look for dev track factories with the same base version (the same trunk lineage)
     *    and compare by build number
     * 2. If none match, cross base versions: lower-base dev factories and non-dev factories
     *    compete, highest minVersion wins
     *
     * Other versions prefer a compatible non-dev factory with the same base version. If none
     * matches, they try same-base dev factories before falling back to older non-dev versions.
     *
     * IDE versions like 2.4.0-ij261-64 use IntelliJ build numbers that are not comparable with
     * Kotlin dev build numbers, so unmapped IDE builds choose the earliest same-base factory.
     *
     * This ensures that a dev build like 2.3.20-dev-7791 doesn't incorrectly match a 2.3.20-Beta1
     * factory just because beta > dev in maturity ordering.
     */
    internal fun resolveFactory(
      knownVersion: KotlinToolingVersion? = null,
      factories: Sequence<Factory> = loadFactories(),
    ): Factory {
      // TODO short-circuit if we hit a factory with the exact version
      val factoryDataList =
        factories
          .mapNotNull { factory ->
            // Filter out any factories that can't compute the Kotlin version, as
            // they're _definitely_ not compatible
            try {
              FactoryData(factory.currentVersion, factory)
            } catch (_: Throwable) {
              null
            }
          }
          .toList()

      val currentVersion =
        knownVersion
          ?: factoryDataList.firstOrNull()?.version?.let(::applyBuiltInAliases)
          ?: error("No factories available")

      val targetFactory = resolveFactoryForVersion(currentVersion, factoryDataList)
      return targetFactory
        ?: error(
          """
            Unrecognized Kotlin version!

            Available factories for: ${factories.joinToString(separator = "\n") { it.minVersion }}
            Detected version(s): ${factories.map { it.currentVersion }.distinct().joinToString(separator = "\n")}
          """
            .trimIndent(),
        )
    }

    /**
     * Applies built-in aliases so detected versions resolve the same way as versions passed in by
     * the compiler plugin registrar. CLI-only versions keep their original version here.
     */
    private fun applyBuiltInAliases(version: KotlinToolingVersion): KotlinToolingVersion {
      val aliased = CompilerVersionAliases.map(version)
      if (aliased == null) {
        return version
      }
      return aliased
    }

    private fun resolveFactoryForVersion(
      currentVersion: KotlinToolingVersion,
      factoryDataList: List<FactoryData>,
    ): Factory? {
      if (currentVersion.isIdeBuild) {
        findLowestSameBaseFactory(currentVersion, factoryDataList)?.let {
          return it
        }
      }

      // If current version is DEV, try same-base DEV track factories first. Only same-base dev
      // factories share the current version's trunk lineage; a dev factory for an older base
      // version is just an older snapshot of trunk and shouldn't outrank a newer stable factory.
      if (currentVersion.isDev) {
        val sameBaseDevFactories = factoryDataList.filter {
          val minVersion = KotlinToolingVersion(it.factory.minVersion)
          minVersion.isDev && minVersion.hasSameBaseVersionAs(currentVersion)
        }

        val sameBaseDevMatch = findHighestCompatibleFactory(currentVersion, sameBaseDevFactories)
        if (sameBaseDevMatch != null) {
          return sameBaseDevMatch
        }

        // Crossing base versions: lower-base dev factories and non-dev factories compete,
        // highest minVersion wins (e.g. a 2.4.0 stable factory outranks 2.4.0-dev-2124, and a
        // 2.4.10-dev factory would outrank both).
        // Non-dev factories are compared against the base version (dev classifier stripped),
        // because 2.2.20-dev-5812 is a dev build OF 2.2.20 and should match the 2.2.20 factory,
        // but KotlinToolingVersion ordering puts DEV < STABLE so the comparison would
        // otherwise exclude it.
        val baseVersion =
          KotlinToolingVersion(
            currentVersion.major,
            currentVersion.minor,
            currentVersion.patch,
            null,
          )
        return factoryDataList
          .filter {
            val minVersion = KotlinToolingVersion(it.factory.minVersion)
            if (minVersion.isDev) {
              currentVersion >= minVersion
            } else {
              baseVersion >= minVersion
            }
          }
          .maxByOrNull { KotlinToolingVersion(it.factory.minVersion) }
          ?.factory
      }

      // Same-base dev factories provide a fallback when no release factory matches this base
      // version.
      val candidateFactories = factoryDataList.filter {
        val minVersion = KotlinToolingVersion(it.factory.minVersion)
        !minVersion.isDev || minVersion.hasSameBaseVersionAs(currentVersion)
      }
      return findHighestCompatibleFactory(currentVersion, candidateFactories)
    }

    private fun findHighestCompatibleFactory(
      currentVersion: KotlinToolingVersion,
      factoryDataList: List<FactoryData>,
    ): Factory? {
      return factoryDataList
        .filter { (_, factory) -> currentVersion >= KotlinToolingVersion(factory.minVersion) }
        .maxByOrNull { (_, factory) -> KotlinToolingVersion(factory.minVersion) }
        ?.factory
    }

    private fun findLowestSameBaseFactory(
      currentVersion: KotlinToolingVersion,
      factoryDataList: List<FactoryData>,
    ): Factory? {
      return factoryDataList
        .filter { (_, factory) ->
          KotlinToolingVersion(factory.minVersion).hasSameBaseVersionAs(currentVersion)
        }
        .minByOrNull { (_, factory) -> KotlinToolingVersion(factory.minVersion) }
        ?.factory
    }

    public fun create(knownVersion: KotlinToolingVersion? = null): CompatContext =
      resolveFactory(knownVersion).create()
  }

  public interface Factory {
    public val minVersion: String

    /** Attempts to get the current compiler version or throws and exception if it cannot. */
    public val currentVersion: String
      get() = loadCompilerVersionString()

    public fun create(): CompatContext

    public companion object Companion {
      private const val COMPILER_VERSION_FILE = "META-INF/compiler.version"

      public fun loadCompilerVersion(): KotlinToolingVersion {
        return KotlinToolingVersion(loadCompilerVersionString())
      }

      public fun loadCompilerVersionOrNull(): KotlinToolingVersion? {
        return loadCompilerVersionStringOrNull()?.let(::KotlinToolingVersion)
      }

      public fun loadCompilerVersionString(): String {
        return loadCompilerVersionStringOrNull()
          ?: throw AssertionError(
            "'$COMPILER_VERSION_FILE' not found in the classpath or was blank",
          )
      }

      public fun loadCompilerVersionStringOrNull(): String? {
        val inputStream =
          FirExtensionRegistrar::class.java.classLoader?.getResourceAsStream(COMPILER_VERSION_FILE)
            ?: return null
        return inputStream.bufferedReader().use { it.readText() }.takeUnless { it.isBlank() }
      }
    }
  }

  /** Creates a compiler configuration with the default services required by this compiler. */
  @CompatApi(
    since = "2.4.0",
    reason = CompatApi.Reason.ABI_CHANGE,
    message = "CompilerConfiguration.create() replaced direct construction",
  )
  public fun createCompilerConfigurationCompat(): CompilerConfiguration =
    createCompilerConfiguration()

  /**
   * Creates a top-level function with [callableId] and specified [returnType].
   *
   * Type and value parameters can be configured with [config] builder.
   *
   * @param containingFileName defines the name for a newly created file with this property. The
   *   full file path would be `package/of/the/property/containingFileName.kt. If null is passed,
   *   then `__GENERATED BUILTINS DECLARATIONS__.kt` would be used
   */
  @CompatApi(
    since = "2.3.0",
    reason = CompatApi.Reason.ABI_CHANGE,
    message = "containingFileName parameter was added",
  )
  @ExperimentalTopLevelDeclarationsGenerationApi
  public fun FirExtension.createTopLevelFunction(
    key: GeneratedDeclarationKey,
    callableId: CallableId,
    returnType: ConeKotlinType,
    containingFileName: String? = null,
    config: SimpleFunctionBuildingContext.() -> Unit = {},
  ): FirNamedFunction =
    createTopLevelFunctionNative(key, callableId, returnType, containingFileName, config)

  /**
   * Creates a top-level function with [callableId] and return type provided by
   * [returnTypeProvider]. Use this overload when return type references type parameters of the
   * created function.
   *
   * Type and value parameters can be configured with [config] builder.
   *
   * @param containingFileName defines the name for a newly created file with this property. The
   *   full file path would be `package/of/the/property/containingFileName.kt. If null is passed,
   *   then `__GENERATED BUILTINS DECLARATIONS__.kt` would be used
   */
  @CompatApi(
    since = "2.3.0",
    reason = CompatApi.Reason.ABI_CHANGE,
    message = "containingFileName parameter was added",
  )
  @ExperimentalTopLevelDeclarationsGenerationApi
  public fun FirExtension.createTopLevelFunction(
    key: GeneratedDeclarationKey,
    callableId: CallableId,
    returnTypeProvider: (List<FirTypeParameter>) -> ConeKotlinType,
    containingFileName: String? = null,
    config: SimpleFunctionBuildingContext.() -> Unit = {},
  ): FirNamedFunction =
    createTopLevelFunctionNative(key, callableId, returnTypeProvider, containingFileName, config)

  /**
   * Creates a member function for [owner] with specified [returnType].
   *
   * Return type is [FirFunction] instead of `FirSimpleFunction` because it was renamed to
   * `FirNamedFunction` in Kotlin 2.3.20.
   */
  @CompatApi(
    since = "2.3.20",
    reason = CompatApi.Reason.ABI_CHANGE,
    message = "FirSimpleFunction was renamed to FirNamedFunction",
  )
  public fun FirExtension.createMemberFunction(
    owner: FirClassSymbol<*>,
    key: GeneratedDeclarationKey,
    name: Name,
    returnType: ConeKotlinType,
    config: SimpleFunctionBuildingContext.() -> Unit = {},
  ): FirNamedFunction = createMemberFunctionNative(owner, key, name, returnType, config)

  /**
   * Creates a member function for [owner] with return type provided by [returnTypeProvider].
   *
   * Return type is [FirFunction] instead of `FirSimpleFunction` because it was renamed to
   * `FirNamedFunction` in Kotlin 2.3.20.
   */
  @CompatApi(
    since = "2.3.20",
    reason = CompatApi.Reason.ABI_CHANGE,
    message = "FirSimpleFunction was renamed to FirNamedFunction",
  )
  public fun FirExtension.createMemberFunction(
    owner: FirClassSymbol<*>,
    key: GeneratedDeclarationKey,
    name: Name,
    returnTypeProvider: (List<FirTypeParameter>) -> ConeKotlinType,
    config: SimpleFunctionBuildingContext.() -> Unit = {},
  ): FirNamedFunction = createMemberFunctionNative(owner, key, name, returnTypeProvider, config)

  /** Copies this status with the requested override flag. */
  @CompatApi(
    since = "2.5.0-dev-10106",
    reason = CompatApi.Reason.ABI_CHANGE,
    message = "FirDeclarationStatus.copy added isRichError",
  )
  public fun FirDeclarationStatus.copyWithOverrideCompat(
    isOverride: Boolean,
  ): FirDeclarationStatus = copy(isOverride = isOverride)

  // Changed to a new KtSourceElementOffsetStrategy overload in Kotlin 2.3.0
  @CompatApi(
    since = "2.5.0-dev-6460",
    reason = CompatApi.Reason.ABI_CHANGE,
    message = "fakeElement moved from an extension to a member function",
  )
  public fun KtSourceElement.fakeElementCompat(
    newKind: KtFakeSourceElementKind,
    startOffset: Int = -1,
    endOffset: Int = -1,
  ): KtSourceElement =
    fakeElementCompat(
      newKind,
      if (startOffset == -1 && endOffset == -1) KtSourceElementOffsetStrategy.Default
      else
        KtSourceElementOffsetStrategy.Custom.Initialized(
          if (startOffset == -1) this.startOffset else startOffset,
          if (endOffset == -1) this.endOffset else endOffset,
        ),
    )

  /** Returns the default value's source for diagnostics, if the compiler exposes it. */
  @CompatApi(
    since = "2.5.0-dev-6810",
    reason = CompatApi.Reason.RENAMED,
    message = "defaultValueSource was renamed to resolvedDefaultValueSource",
  )
  public fun FirValueParameterSymbol.defaultValueSourceCompat(): KtSourceElement? =
    resolvedDefaultValue?.source

  @CompatApi(
    since = "2.3.20",
    reason = CompatApi.Reason.COMPAT,
    message =
      "We use FirFunction instead of FirSimpleFunction or FirNamedFunction to better interop and occasionally need to check for certain that this is a named function",
  )
  public fun FirFunction.isNamedFunction(): Boolean = this is FirNamedFunction

  /**
   * Builds a member function using the version-appropriate builder.
   *
   * This abstraction exists because `FirSimpleFunctionBuilder` was renamed to
   * `FirNamedFunctionBuilder` in Kotlin 2.3.20, causing linkage failures at runtime.
   *
   * @param owner The class that will contain this function
   * @param returnTypeProvider Provider for the return type, called after type parameters are added
   * @param callableId The callable ID for the function
   * @param origin The declaration origin
   * @param visibility The visibility of the function
   * @param modality The modality of the function
   * @param body Configuration block for type parameters and value parameters
   */
  @CompatApi(
    since = "2.3.20",
    reason = CompatApi.Reason.RENAMED,
    message = "FirSimpleFunctionBuilder was renamed to FirNamedFunctionBuilder",
  )
  public fun FirDeclarationGenerationExtension.buildMemberFunction(
    owner: FirClassLikeSymbol<*>,
    returnTypeProvider: (List<FirTypeParameterRef>) -> ConeKotlinType,
    callableId: CallableId,
    origin: FirDeclarationOrigin,
    visibility: Visibility,
    modality: Modality,
    body: FunctionBuilderScope.() -> Unit,
  ): FirNamedFunction = buildNamedFunction {
    resolvePhase = FirResolvePhase.BODY_RESOLVE
    moduleData = session.moduleData
    this.origin = origin

    setSourceAndLocality(owner)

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

    body()

    // Must go after body() because type parameters are added there
    this.returnTypeRef = returnTypeProvider(typeParameters).toFirResolvedTypeRef()
  }

  /**
   * A stable interface for configuring function builders across Kotlin compiler versions.
   *
   * This abstraction exists because `FirSimpleFunctionBuilder` was renamed to
   * `FirNamedFunctionBuilder` in Kotlin 2.3.20, causing linkage failures at runtime.
   */
  public typealias FunctionBuilderScope = FirNamedFunctionBuilder

  @CompatApi(
    since = "2.3.20",
    reason = CompatApi.Reason.ABI_CHANGE,
    message =
      "usages of IrDeclarationOrigin constants are getting inlined and causing runtime failures, so we have a non-inline version to defeat this inlining",
  )
  @IgnorableReturnValue
  public fun IrProperty.addBackingFieldCompat(builder: IrFieldBuilder.() -> Unit = {}): IrField =
    addBackingField(builder)

  @CompatApi(
    since = "2.3.20-Beta2",
    reason = CompatApi.Reason.COMPAT,
    message =
      "External repeatable annotations are not readable in IR until 2.3.20-Beta2. https://youtrack.jetbrains.com/issue/KT-83185",
  )
  public val supportsExternalRepeatableAnnotations: Boolean
    get() = dev.zacsweers.metro.compiler.compat.supportsExternalRepeatableAnnotations

  @CompatApi(
    since = "2.3.20",
    reason = CompatApi.Reason.COMPAT,
    message =
      """
        IR doesn't support reporting source-less elements until 2.3.20.
        Note that this is somewhat fluid across the 2.3.20 dev builds
      """,
  )
  public val supportsSourcelessIrDiagnostics: Boolean
    get() = dev.zacsweers.metro.compiler.compat.supportsSourcelessIrDiagnostics

  @CompatApi(
    since = "2.3.20",
    reason = CompatApi.Reason.COMPAT,
    message =
      "2.3.20 introduced source-aware declaration finders that automatically record backend plugin lookups for incremental compilation",
  )
  public val supportsAutomaticDeclarationFinderTracking: Boolean
    get() = dev.zacsweers.metro.compiler.compat.supportsAutomaticDeclarationFinderTracking

  @CompatApi(
    since = "2.4.0",
    reason = CompatApi.Reason.COMPAT,
    message = "2.4.0 invalidates incremental compilation when annotation arguments change",
  )
  public val supportsAnnotationArgumentInvalidation: Boolean
    get() = dev.zacsweers.metro.compiler.compat.supportsAnnotationArgumentInvalidation

  @CompatApi(
    since = "2.4.20-dev-6138",
    reason = CompatApi.Reason.COMPAT,
    message = "2.4.20-dev-6138 supports Metro's metadata-visible IR-generated classes",
  )
  public val supportsIrGeneratedClasses: Boolean
    get() = dev.zacsweers.metro.compiler.compat.supportsIrGeneratedClasses

  /** Returns the configured severity, or `null` when the diagnostic is disabled. */
  @CompatApi(
    since = "2.3.20",
    reason = CompatApi.Reason.COMPAT,
    message = "Effective diagnostic severity is protected in Kotlin 2.3.0 and 2.3.10",
  )
  public fun AbstractKtDiagnosticFactory.getEffectiveSeverityCompat(
    languageVersionSettings: LanguageVersionSettings,
  ): Severity? = getEffectiveSeverityCompat2(languageVersionSettings)

  @CompatApi(
    since = "2.3.20-dev-7621",
    reason = CompatApi.Reason.COMPAT,
    message =
      """
        Compat backport for the new sourceless CompilerMessageSourceLocation
        https://github.com/JetBrains/kotlin/commit/5ba8a58457f2e6b4f8a943d0c17104cda6cd4484
      """,
  )
  public fun KtSourcelessDiagnosticFactory.createCompat(
    message: String,
    location: CompilerMessageSourceLocation?,
    languageVersionSettings: LanguageVersionSettings,
  ): KtDiagnosticWithoutSource? = createCompat2(message, location, languageVersionSettings)

  @CompatApi(
    since = "2.3.20-dev-7621",
    reason = CompatApi.Reason.COMPAT,
    message =
      """
        Compat backport for the new sourceless reporting
        https://github.com/JetBrains/kotlin/commit/5ba8a58457f2e6b4f8a943d0c17104cda6cd4484
      """,
  )
  public fun IrDiagnosticReporter.reportCompat(
    factory: KtSourcelessDiagnosticFactory,
    message: String,
  ): Unit = report(factory, message)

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
  public fun KtDiagnostic.withSeverityCompat(severity: Severity): KtDiagnostic =
    withSeverity(severity)

  @CompatApi(
    since = "2.4.0",
    reason = CompatApi.Reason.ABI_CHANGE,
    message = "Stable wrapper over IrDiagnosticReporter.at().report() chain",
  )
  public fun <A : Any> IrDiagnosticReporter.reportAt(
    declaration: IrDeclaration,
    factory: KtDiagnosticFactory1<A>,
    a: A,
  ): Unit = at(declaration, declaration.file).report(factory, a)

  @CompatApi(
    since = "2.4.0",
    reason = CompatApi.Reason.ABI_CHANGE,
    message = "Stable wrapper over IrDiagnosticReporter.at().report() chain",
  )
  public fun <A : Any> IrDiagnosticReporter.reportAt(
    element: IrElement,
    file: IrFile,
    factory: KtDiagnosticFactory1<A>,
    a: A,
  ): Unit = at(element, file).report(factory, a)

  @CompatApi(
    since = "2.4.0",
    reason = CompatApi.Reason.ABI_CHANGE,
    message = "2.4 moved APIs around here",
  )
  public fun CompilerPluginRegistrar.ExtensionStorage.registerFirExtensionCompat(
    extension: FirExtensionRegistrar,
  ): Unit = FirExtensionRegistrarAdapter.registerExtension(extension)

  @CompatApi(
    since = "2.4.0",
    reason = CompatApi.Reason.ABI_CHANGE,
    message = "2.4 moved APIs around here",
  )
  public fun CompilerPluginRegistrar.ExtensionStorage.registerIrExtensionCompat(
    extension: IrGenerationExtension,
  ): Unit = IrGenerationExtension.registerExtension(extension)

  @CompatApi(
    since = "2.4.0",
    reason = CompatApi.Reason.ABI_CHANGE,
    message = "2.4 introduced IrAnnotation for IrConstructorCall",
  )
  public fun createIrGeneratedDeclarationsRegistrar(
    pluginContext: IrPluginContext,
  ): IrGeneratedDeclarationsRegistrarCompat {
    val registrar = pluginContext.metadataDeclarationRegistrar
    return if (pluginContext.languageVersionSettings.companionBlocksEnabledCompat())
      registrar.workaroundCompanionBlockBugs()
    else registrar
  }

  @CompatApi(
    since = "2.4.0",
    reason = CompatApi.Reason.ABI_CHANGE,
    message = "2.4 introduced IrAnnotation for IrConstructorCall",
  )
  public fun IrBuilder.irAnnotationCompat(
    callee: IrConstructorSymbol,
    typeArguments: List<IrType>,
  ): IrAnnotation = irAnnotation(callee, typeArguments)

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

  /** Lets a FIR-generated file use normal output tracking for incremental compilation. */
  @CompatApi(
    since = "2.5.0-dev-7307",
    reason = CompatApi.Reason.ABI_CHANGE,
    message = "fileForTopLevelPluginDeclarations moved from backend.common to ir",
  )
  public fun IrFile.clearTopLevelPluginFileMarkerCompat() {
    fileForTopLevelPluginDeclarationsCompat = false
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

  /** Abstraction over the newer DeclarationFinder APIs. Can remove on 2.3.20+ */
  public typealias DeclarationFinderCompat = DeclarationFinder

  @CompatApi(
    since = "2.3.20",
    reason = CompatApi.Reason.ABI_CHANGE,
    message =
      "2.3.20 introduced source-aware declaration finders; 2.4 replaced reference* APIs with DeclarationFinder APIs",
  )
  public fun IrPluginContext.finderForBuiltinsCompat(): DeclarationFinderCompat = finderForBuiltins

  @CompatApi(
    since = "2.3.20",
    reason = CompatApi.Reason.ABI_CHANGE,
    message =
      "2.3.20 introduced source-aware declaration finders; 2.4 replaced reference* APIs with DeclarationFinder APIs",
  )
  public fun IrPluginContext.finderForSourceCompat(fromFile: IrFile): DeclarationFinderCompat =
    fromFile.finderForSource

  @Deprecated(
    "use `evaluateAs` instead",
    level = DeprecationLevel.ERROR,
    replaceWith = ReplaceWith("evaluateAs<T>(session)"),
  )
  @CompatApi(
    since = "2.4.0",
    reason = CompatApi.Reason.ABI_CHANGE,
    message = "2.4 changed the inline API's use of .result",
  )
  public fun <T : FirElement> FirExpression.evaluateAsCompat(
    session: FirSession,
    tKlass: kotlin.reflect.KClass<T>,
  ): T? = error("use `evaluateAs` instead")

  public fun FirClassLikeDeclaration.getDeprecationsProviderCompat(
    session: FirSession,
  ): DeprecationsProvider = getDeprecationsProvider(session)

  public fun FirCallableDeclaration.getDeprecationsProviderCompat(
    session: FirSession,
  ): DeprecationsProvider = getDeprecationsProvider(session)

  @Deprecated("Use more specific receiver overloads instead", level = DeprecationLevel.ERROR)
  @CompatApi(
    since = "2.4.0-Beta2",
    reason = CompatApi.Reason.ABI_CHANGE,
    message = "2.4 changed to use more specific receivers",
  )
  public fun FirAnnotationContainer.getDeprecationsProviderCompat(
    session: FirSession,
  ): DeprecationsProvider? = error("Use more specific receiver overloads instead")

  @CompatApi(
    since = "2.4.0",
    reason = CompatApi.Reason.ABI_CHANGE,
    message = "2.4 removed the session parameter from FirAnnotation argument helpers",
  )
  public fun FirAnnotation.getBooleanArgumentCompat(name: Name, session: FirSession): Boolean? =
    withSession(session) { getBooleanArgument(name) }

  @CompatApi(
    since = "2.4.0",
    reason = CompatApi.Reason.ABI_CHANGE,
    message = "2.4 removed the session parameter from FirAnnotation argument helpers",
  )
  public fun FirAnnotation.getStringArgumentCompat(name: Name, session: FirSession): String? =
    withSession(session) { getStringArgument(name) }

  @CompatApi(
    since = "2.4.0-Beta2",
    reason = CompatApi.Reason.COMPAT,
    message =
      "This is an inline API and it used some ABI-changed internal logic. This is a non-inline one",
  )
  public fun buildValueParameterCopyCompat(
    original: FirValueParameter,
    init: FirValueParameterBuilder.() -> Unit,
  ): FirValueParameter = buildValueParameterCopy(original, init)

  /**
   * Version-safe access to Kotlin's plugin-generated fake source kind. Kotlin 2.4.20 split
   * `PluginGenerated` into nested variants such as `PluginGenerated.Default`, and direct constant
   * references can be inlined into Metro code that runs on older compilers.
   */
  @CompatApi(
    since = "2.4.20-dev-3583",
    reason = CompatApi.Reason.ABI_CHANGE,
    message = "2.4.20-dev-3583 split PluginGenerated into nested source element kinds",
  )
  public val pluginGeneratedSourceElementKind: KtFakeSourceElementKind
    get() = pluginGeneratedSourceElementKind()

  @CompatApi(
    since = "2.4.20-dev-3583",
    reason = CompatApi.Reason.ABI_CHANGE,
    message = "2.4.20-dev-3583 upstreamed custom Kotlin-like IR name rendering",
  )
  public fun IrElement.dumpKotlinLikeCompat(
    options: KotlinLikeDumpOptions,
    classNameTransformer: (context: IrDeclaration?, declaration: IrDeclarationWithName) -> String,
  ): String = dumpKotlinLike(options, classNameTransformer)

  /**
   * Returns the compiler's configured [MessageCollector], or a non-silent fallback if no collector
   * was installed. Metro still needs a message sink before an IR/FIR diagnostic reporter exists,
   * such as while validating plugin options or reporting registrar-level debug output.
   */
  @OptIn(MessageCollectorAccess::class)
  @CompatApi(
    since = "2.4.20",
    reason = CompatApi.Reason.COMPAT,
    message = "MessageCollector access is being phased out in favor of diagnostic reporters",
  )
  public fun CompilerConfiguration.messageCollectorCompat(): MessageCollector {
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

  /** Builds a fully qualified resolved qualifier for [classSymbol]. */
  @CompatApi(
    since = "2.4.20-Beta2",
    reason = CompatApi.Reason.ABI_CHANGE,
    message = "FirResolvedQualifier.symbol was renamed and isFullyQualified was removed",
  )
  public fun buildResolvedQualifierCompat(
    classId: ClassId,
    classSymbol: FirClassLikeSymbol<*>,
    classType: ConeKotlinType,
  ): FirResolvedQualifier = buildResolvedQualifier {
    packageFqName = classId.packageFqName
    relativeClassFqName = classId.relativeClassName
    setSymbolAndQualifier(classId, classSymbol)
    resolvedToCompanionObject = false
    coneTypeOrNull = classType
  }

  /** Creates an empty external package fragment using this module. */
  @CompatApi(
    since = "2.5.0-dev-498",
    reason = CompatApi.Reason.ABI_CHANGE,
    message =
      "createEmptyExternalPackageFragment now takes IrModuleFragment instead of ModuleDescriptor",
  )
  public fun IrModuleFragment.createEmptyExternalPackageFragmentCompat(
    packageName: String,
  ): IrPackageFragment = createEmptyExternalPackageFragment(FqName(packageName))

  @CompatApi(
    since = "2.4.20-Beta2",
    reason = CompatApi.Reason.ABI_CHANGE,
    message = "IrAnnotation arguments moved from getValueArgument(Name) to argumentMapping",
  )
  public fun IrConstructorCall.getAnnotationArgumentCompat(name: Name): IrExpression? =
    getAnnotationArgument(name)

  /** Whether Metro supports companion blocks with this adapter. */
  @CompatApi(
    since = "2.5.0-dev-7307",
    reason = CompatApi.Reason.COMPAT,
    message =
      "Metro's companion-block support starts with the 2.5.0-dev-7307 adapter (Kotlin 2.5.0-Beta1). Older adapters report false.",
  )
  public val supportsCompanionBlocks: Boolean
    get() = dev.zacsweers.metro.compiler.compat.supportsCompanionBlocks

  /** Checks whether companion blocks are enabled for this compilation. */
  @CompatApi(
    since = "2.5.0-dev-6460",
    reason = CompatApi.Reason.COMPAT,
    message = "The 2.5.0-dev-6460 adapter reads LanguageFeature.CompanionBlocks",
  )
  public fun LanguageVersionSettings.companionBlocksEnabledCompat(): Boolean =
    companionBlocksFeature?.let { supportsFeature(it) } == true

  /** Whether this callable is declared in a companion block. */
  @CompatApi(
    since = "2.5.0-dev-6460",
    reason = CompatApi.Reason.COMPAT,
    message =
      "The 2.5.0-dev-6460 adapter reads FirCallableSymbol.isCompanionBlockMember. Older adapters report false.",
  )
  public val FirCallableSymbol<*>.isCompanionBlockMemberCompat: Boolean
    get() = isCompanionBlockMember

  /**
   * Returns a copy of this generated function as a companion-block member of [owner]. The copy
   * keeps the function's symbol. This takes [FirFunction] because the named-function type has
   * different names across supported compilers.
   */
  @CompatApi(
    since = "2.5.0-dev-6460",
    reason = CompatApi.Reason.COMPAT,
    message =
      "Companion-block functions require a receiverless FIR copy, static status, and containingClassForStaticMemberAttr. Implemented by the 2.5.0-dev-6460 adapter.",
  )
  public fun FirFunction.markAsCompanionBlockMemberCompat(
    owner: FirClassSymbol<*>,
  ): FirNamedFunction = (this as FirNamedFunction).markAsCompanionBlockMember(owner)
}

private data class FactoryData(
  val version: KotlinToolingVersion,
  val factory: CompatContext.Factory,
) {
  companion object {
    operator fun invoke(version: String, factory: CompatContext.Factory): FactoryData =
      FactoryData(KotlinToolingVersion(version), factory)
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
