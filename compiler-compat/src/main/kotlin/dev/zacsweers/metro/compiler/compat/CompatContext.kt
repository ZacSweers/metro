// Copyright (C) 2025 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.compat

import java.util.ServiceLoader
import kotlin.reflect.KClass
import org.jetbrains.kotlin.AbstractKtSourceElement
import org.jetbrains.kotlin.GeneratedDeclarationKey
import org.jetbrains.kotlin.KtFakeSourceElementKind
import org.jetbrains.kotlin.KtSourceElement
import org.jetbrains.kotlin.backend.common.extensions.IrGenerationExtension
import org.jetbrains.kotlin.backend.common.extensions.IrPluginContext
import org.jetbrains.kotlin.cli.common.messages.CompilerMessageSourceLocation
import org.jetbrains.kotlin.cli.common.messages.MessageCollector
import org.jetbrains.kotlin.compiler.plugin.CompilerPluginRegistrar
import org.jetbrains.kotlin.config.CompilerConfiguration
import org.jetbrains.kotlin.config.LanguageVersionSettings
import org.jetbrains.kotlin.descriptors.EffectiveVisibility
import org.jetbrains.kotlin.descriptors.Modality
import org.jetbrains.kotlin.descriptors.Visibility
import org.jetbrains.kotlin.diagnostics.AbstractKtDiagnosticFactory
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
import org.jetbrains.kotlin.diagnostics.KtSourcelessDiagnosticFactory
import org.jetbrains.kotlin.diagnostics.Severity
import org.jetbrains.kotlin.fir.FirAnnotationContainer
import org.jetbrains.kotlin.fir.FirElement
import org.jetbrains.kotlin.fir.FirSession
import org.jetbrains.kotlin.fir.declarations.DeprecationsProvider
import org.jetbrains.kotlin.fir.declarations.FirDeclarationOrigin
import org.jetbrains.kotlin.fir.declarations.FirDeclarationStatus
import org.jetbrains.kotlin.fir.declarations.FirFile
import org.jetbrains.kotlin.fir.declarations.FirFunction
import org.jetbrains.kotlin.fir.declarations.FirTypeParameter
import org.jetbrains.kotlin.fir.declarations.FirTypeParameterRef
import org.jetbrains.kotlin.fir.declarations.FirValueParameter
import org.jetbrains.kotlin.fir.declarations.builder.FirValueParameterBuilder
import org.jetbrains.kotlin.fir.expressions.FirAnnotation
import org.jetbrains.kotlin.fir.expressions.FirExpression
import org.jetbrains.kotlin.fir.expressions.FirResolvedQualifier
import org.jetbrains.kotlin.fir.extensions.DeclarationGenerationContext
import org.jetbrains.kotlin.fir.extensions.ExperimentalTopLevelDeclarationsGenerationApi
import org.jetbrains.kotlin.fir.extensions.FirDeclarationGenerationExtension
import org.jetbrains.kotlin.fir.extensions.FirExtension
import org.jetbrains.kotlin.fir.extensions.FirExtensionRegistrar
import org.jetbrains.kotlin.fir.extensions.FirSupertypeGenerationExtension
import org.jetbrains.kotlin.fir.extensions.predicate.LookupPredicate
import org.jetbrains.kotlin.fir.plugin.ClassBuildingContext
import org.jetbrains.kotlin.fir.plugin.SimpleFunctionBuildingContext
import org.jetbrains.kotlin.fir.resolve.TypeResolutionConfiguration
import org.jetbrains.kotlin.fir.scopes.FirScope
import org.jetbrains.kotlin.fir.symbols.impl.FirCallableSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirClassLikeSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirClassSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirNamedFunctionSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirRegularClassSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirTypeParameterSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirValueParameterSymbol
import org.jetbrains.kotlin.fir.types.ConeKotlinType
import org.jetbrains.kotlin.fir.types.ConeTypeParameterType
import org.jetbrains.kotlin.fir.types.FirTypeRef
import org.jetbrains.kotlin.ir.IrDiagnosticReporter
import org.jetbrains.kotlin.ir.IrElement
import org.jetbrains.kotlin.ir.IrFileEntry
import org.jetbrains.kotlin.ir.builders.IrBuilder
import org.jetbrains.kotlin.ir.builders.declarations.IrFieldBuilder
import org.jetbrains.kotlin.ir.declarations.IrAnnotationContainer
import org.jetbrains.kotlin.ir.declarations.IrDeclaration
import org.jetbrains.kotlin.ir.declarations.IrDeclarationParent
import org.jetbrains.kotlin.ir.declarations.IrDeclarationWithName
import org.jetbrains.kotlin.ir.declarations.IrField
import org.jetbrains.kotlin.ir.declarations.IrFile
import org.jetbrains.kotlin.ir.declarations.IrFunction
import org.jetbrains.kotlin.ir.declarations.IrModuleFragment
import org.jetbrains.kotlin.ir.declarations.IrPackageFragment
import org.jetbrains.kotlin.ir.declarations.IrProperty
import org.jetbrains.kotlin.ir.declarations.IrValueParameter
import org.jetbrains.kotlin.ir.expressions.IrConstructorCall
import org.jetbrains.kotlin.ir.expressions.IrExpression
import org.jetbrains.kotlin.ir.symbols.IrClassSymbol
import org.jetbrains.kotlin.ir.symbols.IrConstructorSymbol
import org.jetbrains.kotlin.ir.symbols.IrPropertySymbol
import org.jetbrains.kotlin.ir.symbols.IrSimpleFunctionSymbol
import org.jetbrains.kotlin.ir.symbols.IrSymbol
import org.jetbrains.kotlin.ir.symbols.IrTypeParameterSymbol
import org.jetbrains.kotlin.ir.types.IrType
import org.jetbrains.kotlin.ir.util.KotlinLikeDumpOptions
import org.jetbrains.kotlin.ir.util.TypeRemapper
import org.jetbrains.kotlin.name.CallableId
import org.jetbrains.kotlin.name.ClassId
import org.jetbrains.kotlin.name.FqName
import org.jetbrains.kotlin.name.Name

public interface CompatContext {

  /**
   * Limits [predicate] to classes. Adapters before Kotlin 2.5.20-dev-8861 don't filter lookups by
   * declaration kind, so they return [predicate] unchanged.
   */
  public fun matchingClasses(predicate: LookupPredicate): LookupPredicate = predicate

  /** Limits [predicate] to top-level functions. Older Kotlin versions return it unchanged. */
  public fun matchingTopLevelFunctions(predicate: LookupPredicate): LookupPredicate = predicate

  /**
   * Limits [predicate] to classes and top-level functions. Older Kotlin versions return it
   * unchanged.
   */
  public fun matchingClassesOrTopLevelFunctions(predicate: LookupPredicate): LookupPredicate =
    predicate

  /** Reads the FIR type parameter across lookup tag ABI changes. */
  public fun typeParameterSymbol(type: ConeTypeParameterType): FirTypeParameterSymbol

  public fun KtDiagnosticsContainer.diagnosticFactory0Compat(
    severity: Severity,
    positioningStrategy: DiagnosticPosition,
    psiType: KClass<*>,
  ): DiagnosticFactory0DelegateProvider

  public fun <A> KtDiagnosticsContainer.diagnosticFactory1Compat(
    severity: Severity,
    positioningStrategy: DiagnosticPosition,
    psiType: KClass<*>,
  ): DiagnosticFactory1DelegateProvider<A>

  public fun <A, B> KtDiagnosticsContainer.diagnosticFactory2Compat(
    severity: Severity,
    positioningStrategy: DiagnosticPosition,
    psiType: KClass<*>,
  ): DiagnosticFactory2DelegateProvider<A, B>

  /**
   * Returns Kotlin's type resolver for this generation callback's owner. Returns null if Kotlin
   * doesn't supply one.
   */
  public fun DeclarationGenerationContext<*>.typeResolverCompat(): CompatTypeResolver?

  /** Adapts [generator] to this Kotlin version's [FirSupertypeGenerationExtension] callbacks. */
  public fun createSupertypeGenerationExtension(
    session: FirSession,
    generator: FirSupertypeGenerator,
  ): FirSupertypeGenerationExtension

  /** Creates a file type-resolution configuration across Kotlin constructor signature changes. */
  public fun createTypeResolutionConfigurationCompat(
    scopes: Iterable<FirScope>,
    useSiteFile: FirFile?,
  ): TypeResolutionConfiguration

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
      // Factories share the compiler resource. Custom factories can still signal that they
      // can't run on this compiler by throwing from currentVersion.
      var version = knownVersion
      val factoryDataList =
        factories
          .mapNotNull { factory ->
            try {
              val reported = factory.currentVersion
              if (version == null) {
                version = applyBuiltInAliases(KotlinToolingVersion(reported))
              }

              FactoryData(factory)
            } catch (_: Throwable) {
              null
            }
          }
          .toList()

      val currentVersion = version ?: error("No factories available")
      return resolveFactoryForVersion(currentVersion, factoryDataList)
        ?: error(
          "Unrecognized Kotlin version $currentVersion! " +
            "Available factories for: ${factoryDataList.joinToString { it.factory.minVersion }}",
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
          val minVersion = it.minVersion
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
            val minVersion = it.minVersion
            if (minVersion.isDev) {
              currentVersion >= minVersion
            } else {
              baseVersion >= minVersion
            }
          }
          .maxByOrNull { it.minVersion }
          ?.factory
      }

      // Same-base dev factories provide a fallback when no release factory matches this base
      // version.
      val candidateFactories = factoryDataList.filter {
        val minVersion = it.minVersion
        !minVersion.isDev || minVersion.hasSameBaseVersionAs(currentVersion)
      }
      return findHighestCompatibleFactory(currentVersion, candidateFactories)
    }

    private fun findHighestCompatibleFactory(
      currentVersion: KotlinToolingVersion,
      factoryDataList: List<FactoryData>,
    ): Factory? {
      return factoryDataList
        .filter { currentVersion >= it.minVersion }
        .maxByOrNull { it.minVersion }
        ?.factory
    }

    private fun findLowestSameBaseFactory(
      currentVersion: KotlinToolingVersion,
      factoryDataList: List<FactoryData>,
    ): Factory? {
      return factoryDataList
        .filter { it.minVersion.hasSameBaseVersionAs(currentVersion) }
        .minByOrNull { it.minVersion }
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

      public fun loadCompilerVersionStringOrNull(): String? = compilerVersionString

      // The compiler classloader and its version are fixed for the lifetime of the plugin.
      private val compilerVersionString: String? by lazy {
        val inputStream =
          FirExtensionRegistrar::class.java.classLoader?.getResourceAsStream(COMPILER_VERSION_FILE)
            ?: return@lazy null
        inputStream.bufferedReader().use { it.readText() }.takeUnless { it.isBlank() }
      }
    }
  }

  /** Creates a compiler configuration with the default services required by this compiler. */
  @CompatApi(
    since = "2.4.0",
    reason = CompatApi.Reason.ABI_CHANGE,
    message = "CompilerConfiguration.create() replaced direct construction",
  )
  public fun createCompilerConfigurationCompat(): CompilerConfiguration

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
  ): FirFunction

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
  ): FirFunction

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
  ): FirFunction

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
  ): FirFunction

  /** Copies this status with the requested override flag. */
  @CompatApi(
    since = "2.5.0-dev-10106",
    reason = CompatApi.Reason.ABI_CHANGE,
    message = "FirDeclarationStatus.copy added isRichError",
  )
  public fun FirDeclarationStatus.copyWithOverrideCompat(isOverride: Boolean): FirDeclarationStatus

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
  ): KtSourceElement

  /** Returns the default value's source for diagnostics, if the compiler exposes it. */
  @CompatApi(
    since = "2.5.0-dev-6810",
    reason = CompatApi.Reason.RENAMED,
    message = "defaultValueSource was renamed to resolvedDefaultValueSource",
  )
  public fun FirValueParameterSymbol.defaultValueSourceCompat(): KtSourceElement?

  @CompatApi(
    since = "2.3.20",
    reason = CompatApi.Reason.COMPAT,
    message =
      "We use FirFunction instead of FirSimpleFunction or FirNamedFunction to better interop and occasionally need to check for certain that this is a named function",
  )
  public fun FirFunction.isNamedFunction(): Boolean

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
  ): FirFunction

  /**
   * A stable interface for configuring function builders across Kotlin compiler versions.
   *
   * This abstraction exists because `FirSimpleFunctionBuilder` was renamed to
   * `FirNamedFunctionBuilder` in Kotlin 2.3.20, causing linkage failures at runtime.
   */
  public interface FunctionBuilderScope {
    public val symbol: FirNamedFunctionSymbol
    public val typeParameters: MutableList<FirTypeParameter>
    public val valueParameters: MutableList<FirValueParameter>
  }

  @CompatApi(
    since = "2.3.20",
    reason = CompatApi.Reason.ABI_CHANGE,
    message =
      "usages of IrDeclarationOrigin constants are getting inlined and causing runtime failures, so we have a non-inline version to defeat this inlining",
  )
  @IgnorableReturnValue
  public fun IrProperty.addBackingFieldCompat(builder: IrFieldBuilder.() -> Unit = {}): IrField

  @CompatApi(
    since = "2.3.20-Beta2",
    reason = CompatApi.Reason.COMPAT,
    message =
      "External repeatable annotations are not readable in IR until 2.3.20-Beta2. https://youtrack.jetbrains.com/issue/KT-83185",
  )
  public val supportsExternalRepeatableAnnotations: Boolean
    get() = false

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
    get() = false

  @CompatApi(
    since = "2.3.20",
    reason = CompatApi.Reason.COMPAT,
    message =
      "2.3.20 introduced source-aware declaration finders that automatically record backend plugin lookups for incremental compilation",
  )
  public val supportsAutomaticDeclarationFinderTracking: Boolean
    get() = false

  @CompatApi(
    since = "2.4.0",
    reason = CompatApi.Reason.COMPAT,
    message = "2.4.0 invalidates incremental compilation when annotation arguments change",
  )
  public val supportsAnnotationArgumentInvalidation: Boolean
    get() = false

  @CompatApi(
    since = "2.4.20-dev-6138",
    reason = CompatApi.Reason.COMPAT,
    message = "2.4.20-dev-6138 supports Metro's metadata-visible IR-generated classes",
  )
  public val supportsIrGeneratedClasses: Boolean
    get() = false

  /** Returns the configured severity, or `null` when the diagnostic is disabled. */
  @CompatApi(
    since = "2.3.20",
    reason = CompatApi.Reason.COMPAT,
    message = "Effective diagnostic severity is protected in Kotlin 2.3.0 and 2.3.10",
  )
  public fun AbstractKtDiagnosticFactory.getEffectiveSeverityCompat(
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
  public fun KtSourcelessDiagnosticFactory.createCompat(
    message: String,
    location: CompilerMessageSourceLocation?,
    languageVersionSettings: LanguageVersionSettings,
  ): KtDiagnosticWithoutSource?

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
  ) {
    throw NotImplementedError("reportCompat is not implemented on this version of the compiler")
  }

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
  public fun KtDiagnostic.withSeverityCompat(severity: Severity): KtDiagnostic

  @CompatApi(
    since = "2.4.0",
    reason = CompatApi.Reason.ABI_CHANGE,
    message = "Stable wrapper over IrDiagnosticReporter.at().report() chain",
  )
  public fun <A : Any> IrDiagnosticReporter.reportAt(
    declaration: IrDeclaration,
    factory: KtDiagnosticFactory1<A>,
    a: A,
  )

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
  )

  @CompatApi(
    since = "2.4.0",
    reason = CompatApi.Reason.ABI_CHANGE,
    message = "2.4 moved APIs around here",
  )
  context(_: CompilerPluginRegistrar)
  public fun CompilerPluginRegistrar.ExtensionStorage.registerFirExtensionCompat(
    extension: FirExtensionRegistrar,
  )

  @CompatApi(
    since = "2.4.0",
    reason = CompatApi.Reason.ABI_CHANGE,
    message = "2.4 moved APIs around here",
  )
  context(_: CompilerPluginRegistrar)
  public fun CompilerPluginRegistrar.ExtensionStorage.registerIrExtensionCompat(
    extension: IrGenerationExtension,
  )

  @CompatApi(
    since = "2.4.0",
    reason = CompatApi.Reason.ABI_CHANGE,
    message = "2.4 introduced IrAnnotation for IrConstructorCall",
  )
  public fun createIrGeneratedDeclarationsRegistrar(
    pluginContext: IrPluginContext,
  ): IrGeneratedDeclarationsRegistrarCompat

  @CompatApi(
    since = "2.4.0",
    reason = CompatApi.Reason.ABI_CHANGE,
    message = "2.4 introduced IrAnnotation for IrConstructorCall",
  )
  public fun IrBuilder.irAnnotationCompat(
    callee: IrConstructorSymbol,
    typeArguments: List<IrType>,
  ): IrConstructorCall

  @CompatApi(
    since = "2.4.0",
    reason = CompatApi.Reason.ABI_CHANGE,
    message =
      "2.4 changed IrAnnotationContainer.annotations from IrConstructorCall to IrAnnotation",
  )
  public fun IrAnnotationContainer.addAnnotationCompat(annotation: IrConstructorCall) {
    replaceAnnotationsCompat(annotationsCompat() + annotation)
  }

  /** Lets a FIR-generated file use normal output tracking for incremental compilation. */
  @CompatApi(
    since = "2.5.0-dev-7307",
    reason = CompatApi.Reason.ABI_CHANGE,
    message = "fileForTopLevelPluginDeclarations moved from backend.common to ir",
  )
  public fun IrFile.clearTopLevelPluginFileMarkerCompat()

  @CompatApi(
    since = "2.4.0",
    reason = CompatApi.Reason.ABI_CHANGE,
    message =
      "2.4 changed IrAnnotationContainer.annotations from IrConstructorCall to IrAnnotation",
  )
  public fun IrAnnotationContainer.annotationsCompat(): List<IrConstructorCall>

  @CompatApi(
    since = "2.4.0",
    reason = CompatApi.Reason.ABI_CHANGE,
    message =
      "2.4 changed IrAnnotationContainer.annotations from IrConstructorCall to IrAnnotation",
  )
  public fun IrAnnotationContainer.addAnnotationsCompat(annotations: List<IrConstructorCall>) {
    replaceAnnotationsCompat(annotationsCompat() + annotations)
  }

  @CompatApi(
    since = "2.4.0",
    reason = CompatApi.Reason.ABI_CHANGE,
    message =
      "2.4 changed IrAnnotationContainer.annotations from IrConstructorCall to IrAnnotation",
  )
  public fun IrAnnotationContainer.replaceAnnotationsCompat(annotations: List<IrConstructorCall>)

  /** Abstraction over the newer DeclarationFinder APIs. Can remove on 2.3.20+ */
  @CompatApi(
    since = "2.3.20",
    reason = CompatApi.Reason.COMPAT,
    message = "2.3.20 deprecated the old reference* functions",
  )
  public interface DeclarationFinderCompat {
    public fun findClass(classId: ClassId): IrClassSymbol?

    public fun findClassifier(classId: ClassId): IrSymbol?

    public fun findConstructors(classId: ClassId): Collection<IrConstructorSymbol>

    public fun findFunctions(callableId: CallableId): Collection<IrSimpleFunctionSymbol>

    public fun findProperties(callableId: CallableId): Collection<IrPropertySymbol>
  }

  @CompatApi(
    since = "2.3.20",
    reason = CompatApi.Reason.ABI_CHANGE,
    message =
      "2.3.20 introduced source-aware declaration finders; 2.4 replaced reference* APIs with DeclarationFinder APIs",
  )
  public fun IrPluginContext.finderForBuiltinsCompat(): DeclarationFinderCompat

  @CompatApi(
    since = "2.3.20",
    reason = CompatApi.Reason.ABI_CHANGE,
    message =
      "2.3.20 introduced source-aware declaration finders; 2.4 replaced reference* APIs with DeclarationFinder APIs",
  )
  public fun IrPluginContext.finderForSourceCompat(fromFile: IrFile): DeclarationFinderCompat

  @CompatApi(
    since = "2.4.0",
    reason = CompatApi.Reason.ABI_CHANGE,
    message = "2.4 changed the inline API's use of .result",
  )
  public fun <T : FirElement> FirExpression.evaluateAsCompat(
    session: FirSession,
    tKlass: kotlin.reflect.KClass<T>,
  ): T?

  @CompatApi(
    since = "2.4.0-Beta2",
    reason = CompatApi.Reason.ABI_CHANGE,
    message = "2.4 changed to use more specific receivers",
  )
  public fun FirAnnotationContainer.getDeprecationsProviderCompat(
    session: FirSession,
  ): DeprecationsProvider?

  @CompatApi(
    since = "2.4.0",
    reason = CompatApi.Reason.ABI_CHANGE,
    message = "2.4 removed the session parameter from FirAnnotation argument helpers",
  )
  public fun FirAnnotation.getBooleanArgumentCompat(name: Name, session: FirSession): Boolean?

  @CompatApi(
    since = "2.4.0",
    reason = CompatApi.Reason.ABI_CHANGE,
    message = "2.4 removed the session parameter from FirAnnotation argument helpers",
  )
  public fun FirAnnotation.getStringArgumentCompat(name: Name, session: FirSession): String?

  @CompatApi(
    since = "2.4.0-Beta2",
    reason = CompatApi.Reason.COMPAT,
    message =
      "This is an inline API and it used some ABI-changed internal logic. This is a non-inline one",
  )
  public fun buildValueParameterCopyCompat(
    original: FirValueParameter,
    init: FirValueParameterBuilder.() -> Unit,
  ): FirValueParameter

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

  @CompatApi(
    since = "2.4.20-dev-3583",
    reason = CompatApi.Reason.ABI_CHANGE,
    message = "2.4.20-dev-3583 upstreamed custom Kotlin-like IR name rendering",
  )
  public fun IrElement.dumpKotlinLikeCompat(
    options: KotlinLikeDumpOptions,
    classNameTransformer: (context: IrDeclaration?, declaration: IrDeclarationWithName) -> String,
  ): String

  /**
   * Returns the compiler's configured [MessageCollector], or a non-silent fallback if no collector
   * was installed. Metro still needs a message sink before an IR/FIR diagnostic reporter exists,
   * such as while validating plugin options or reporting registrar-level debug output.
   */
  @CompatApi(
    since = "2.4.20",
    reason = CompatApi.Reason.COMPAT,
    message = "MessageCollector access is being phased out in favor of diagnostic reporters",
  )
  public fun CompilerConfiguration.messageCollectorCompat(): MessageCollector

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
  ): FirResolvedQualifier

  /** Creates an empty external package fragment using this module. */
  @CompatApi(
    since = "2.5.0-dev-498",
    reason = CompatApi.Reason.ABI_CHANGE,
    message =
      "createEmptyExternalPackageFragment now takes IrModuleFragment instead of ModuleDescriptor",
  )
  public fun IrModuleFragment.createEmptyExternalPackageFragmentCompat(
    packageName: String,
  ): IrPackageFragment

  @CompatApi(
    since = "2.4.20-Beta2",
    reason = CompatApi.Reason.ABI_CHANGE,
    message = "IrAnnotation arguments moved from getValueArgument(Name) to argumentMapping",
  )
  public fun IrConstructorCall.getAnnotationArgumentCompat(name: Name): IrExpression?

  /** Whether Metro supports companion blocks with this adapter. */
  @CompatApi(
    since = "2.5.0-dev-7307",
    reason = CompatApi.Reason.COMPAT,
    message =
      "Metro's companion-block support starts with the 2.5.0-dev-7307 adapter (Kotlin 2.5.0-Beta1). Older adapters report false.",
  )
  public val supportsCompanionBlocks: Boolean
    get() = false

  /** Checks whether companion blocks are enabled for this compilation. */
  @CompatApi(
    since = "2.5.0-dev-6460",
    reason = CompatApi.Reason.COMPAT,
    message = "The 2.5.0-dev-6460 adapter reads LanguageFeature.CompanionBlocks",
  )
  public fun LanguageVersionSettings.companionBlocksEnabledCompat(): Boolean = false

  /** Whether this callable is declared in a companion block. */
  @CompatApi(
    since = "2.5.0-dev-6460",
    reason = CompatApi.Reason.COMPAT,
    message =
      "The 2.5.0-dev-6460 adapter reads FirCallableSymbol.isCompanionBlockMember. Older adapters report false.",
  )
  public val FirCallableSymbol<*>.isCompanionBlockMemberCompat: Boolean
    get() = false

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
  public fun FirFunction.markAsCompanionBlockMemberCompat(owner: FirClassSymbol<*>): FirFunction {
    error("Companion-block generation requires Kotlin 2.5.0-dev-6460 or later.")
  }

  /**
   * Returns true if declarations in this package fragment can see `internal` declarations in
   * [other]. Adapters copy this check from Kotlin's IR validator in `CheckerUtils.kt`.
   */
  @CompatApi(
    since = "2.5.20-dev-8861",
    reason = CompatApi.Reason.ABI_CHANGE,
    message =
      "DescriptorlessExternalPackageFragmentSymbol was removed and IrModuleFragment.canSeeInternalsOf was added",
  )
  public fun IrPackageFragment.canSeeInternalsOfCompat(other: IrPackageFragment): Boolean

  /** Creates an IR file for [packageName] in this module. The caller adds it to the module. */
  @CompatApi(
    since = "2.5.20-dev-8861",
    reason = CompatApi.Reason.ABI_CHANGE,
    message =
      "The IrFileImpl factory's PackageFragmentDescriptor parameter became a package FqName",
  )
  public fun IrModuleFragment.createFileCompat(
    fileEntry: IrFileEntry,
    packageName: FqName,
  ): IrFile

  /** Copies function parameters using the enclosing class's type substitutions. */
  @CompatApi(
    since = "2.5.20-dev-8861",
    reason = CompatApi.Reason.ABI_CHANGE,
    message = "The signature of IrFunction.copyParametersFrom changed",
  )
  public fun IrFunction.copyParametersFromCompat(
    source: IrFunction,
    substitution: Map<IrTypeParameterSymbol, IrType>,
  )

  /** Copies a receiver and lets Kotlin remap its type when [type] is omitted. */
  @CompatApi(
    since = "2.5.20-dev-8861",
    reason = CompatApi.Reason.ABI_CHANGE,
    message = "The default argument bridge for IrValueParameter.copyTo changed signature",
  )
  public fun IrValueParameter.copyToCompat(owner: IrFunction, type: IrType?): IrValueParameter

  /** Deep-copies this element with fresh symbols. A non-null [remapper] remaps the copy's types. */
  @CompatApi(
    since = "2.5.20-dev-8861",
    reason = CompatApi.Reason.ABI_CHANGE,
    message =
      "The inline deepCopyWithSymbols calls the DeepCopySymbolRemapper constructor, which lost its DescriptorsRemapper parameter",
  )
  public fun IrElement.deepCopyWithSymbolsCompat(
    initialParent: IrDeclarationParent?,
    remapper: TypeRemapper?,
  ): IrElement

  // Kotlin 2.5.20 split FIR statuses by declaration kind and changed the symbol getter signatures.
  // Kotlin's inline status helpers call those getters, so Metro reads statuses through these.
  // modalityCompat, effectiveVisibilityCompat, isOverrideCompat, and resolvedStatusCompat read the
  // resolved status. The others read the raw status, which is available before status resolution.
  @CompatApi(
    since = "2.5.20-dev-8861",
    reason = CompatApi.Reason.ABI_CHANGE,
    message = "The return type of FirClassLikeSymbol.rawStatus changed",
  )
  public val FirClassLikeSymbol<*>.rawClassStatusCompat: FirDeclarationStatus

  @CompatApi(
    since = "2.5.20-dev-8861",
    reason = CompatApi.Reason.ABI_CHANGE,
    message = "The return type of FirClassLikeSymbol.rawStatus changed",
  )
  public val FirClassLikeSymbol<*>.isCompanionCompat: Boolean

  @CompatApi(
    since = "2.5.20-dev-8861",
    reason = CompatApi.Reason.ABI_CHANGE,
    message = "The return type of FirClassLikeSymbol.rawStatus changed",
  )
  public val FirClassLikeSymbol<*>.isInnerCompat: Boolean

  @CompatApi(
    since = "2.5.20-dev-8861",
    reason = CompatApi.Reason.ABI_CHANGE,
    message = "The return type of FirClassLikeSymbol.resolvedStatus changed",
  )
  public val FirClassLikeSymbol<*>.modalityCompat: Modality

  @CompatApi(
    since = "2.5.20-dev-8861",
    reason = CompatApi.Reason.ABI_CHANGE,
    message = "The return type of FirClassLikeSymbol.resolvedStatus changed",
  )
  public val FirClassLikeSymbol<*>.effectiveVisibilityCompat: EffectiveVisibility

  @CompatApi(
    since = "2.5.20-dev-8861",
    reason = CompatApi.Reason.ABI_CHANGE,
    message = "The return type of FirCallableSymbol.rawStatus changed",
  )
  public val FirCallableSymbol<*>.rawCallableStatusCompat: FirDeclarationStatus

  @CompatApi(
    since = "2.5.20-dev-8861",
    reason = CompatApi.Reason.ABI_CHANGE,
    message = "The return type of FirCallableSymbol.resolvedStatus changed",
  )
  public val FirCallableSymbol<*>.resolvedStatusCompat: FirDeclarationStatus

  @CompatApi(
    since = "2.5.20-dev-8861",
    reason = CompatApi.Reason.ABI_CHANGE,
    message = "The return type of FirCallableSymbol.rawStatus changed",
  )
  public val FirCallableSymbol<*>.isLateInitCompat: Boolean

  @CompatApi(
    since = "2.5.20-dev-8861",
    reason = CompatApi.Reason.ABI_CHANGE,
    message = "The return type of FirCallableSymbol.rawStatus changed",
  )
  public val FirCallableSymbol<*>.isConstCompat: Boolean

  @CompatApi(
    since = "2.5.20-dev-8861",
    reason = CompatApi.Reason.ABI_CHANGE,
    message = "The return type of FirCallableSymbol.rawStatus changed",
  )
  public val FirCallableSymbol<*>.isInlineCompat: Boolean

  @CompatApi(
    since = "2.5.20-dev-8861",
    reason = CompatApi.Reason.ABI_CHANGE,
    message = "The return type of FirCallableSymbol.resolvedStatus changed",
  )
  public val FirCallableSymbol<*>.isOverrideCompat: Boolean

  @CompatApi(
    since = "2.5.20-dev-8861",
    reason = CompatApi.Reason.ABI_CHANGE,
    message = "The return type of FirCallableSymbol.rawStatus changed",
  )
  public val FirCallableSymbol<*>.isRawOverrideCompat: Boolean

  @CompatApi(
    since = "2.5.20-dev-8861",
    reason = CompatApi.Reason.ABI_CHANGE,
    message = "The return type of FirCallableSymbol.rawStatus changed",
  )
  public val FirCallableSymbol<*>.isRawOperatorCompat: Boolean

  @CompatApi(
    since = "2.5.20-dev-8861",
    reason = CompatApi.Reason.ABI_CHANGE,
    message = "The return type of FirCallableSymbol.rawStatus changed",
  )
  public val FirCallableSymbol<*>.isRawSuspendCompat: Boolean

  /** Sets these flags on the function being built. A flag that isn't passed is set to false. */
  @CompatApi(
    since = "2.5.20-dev-8861",
    reason = CompatApi.Reason.ABI_CHANGE,
    message =
      "The status builder lambda's receiver changed to FirResolvedCallableDeclarationStatusImpl",
  )
  public fun SimpleFunctionBuildingContext.setFunctionFlagsCompat(
    override: Boolean = false,
    operator: Boolean = false,
    suspend: Boolean = false,
  )

  /** Marks the class being built as a `fun interface`. */
  @CompatApi(
    since = "2.5.20-dev-8861",
    reason = CompatApi.Reason.ABI_CHANGE,
    message =
      "The status builder lambda's receiver changed to FirResolvedClassLikeDeclarationStatusImpl",
  )
  public fun ClassBuildingContext.markFunInterfaceCompat()

  @CompatApi(
    since = "2.5.20-dev-8861",
    reason = CompatApi.Reason.ABI_CHANGE,
    message = "reportOn's optional positioning parameter changed to PositioningStrategyKind",
  )
  context(_: DiagnosticContext)
  public fun DiagnosticReporter.reportOnCompat(
    element: AbstractKtSourceElement?,
    factory: KtDiagnosticFactory0,
  )

  @CompatApi(
    since = "2.5.20-dev-8861",
    reason = CompatApi.Reason.ABI_CHANGE,
    message = "reportOn's optional positioning parameter changed to PositioningStrategyKind",
  )
  context(_: DiagnosticContext)
  public fun <A : Any> DiagnosticReporter.reportOnCompat(
    element: AbstractKtSourceElement?,
    factory: KtDiagnosticFactory1<A>,
    a: A,
  )

  @CompatApi(
    since = "2.5.20-dev-8861",
    reason = CompatApi.Reason.ABI_CHANGE,
    message = "reportOn's optional positioning parameter changed to PositioningStrategyKind",
  )
  context(_: DiagnosticContext)
  public fun <A : Any, B : Any> DiagnosticReporter.reportOnCompat(
    element: AbstractKtSourceElement?,
    factory: KtDiagnosticFactory2<A, B>,
    a: A,
    b: B,
  )

  /** Resolves [typeRef] to a cone type. It allows bare types and leaves type aliases unexpanded. */
  @CompatApi(
    since = "2.5.20-dev-8861",
    reason = CompatApi.Reason.ABI_CHANGE,
    message = "FirTypeResolver.resolveType added an expandUnionComponents parameter",
  )
  public fun resolveTypeCompat(
    session: FirSession,
    typeRef: FirTypeRef,
    configuration: TypeResolutionConfiguration,
  ): ConeKotlinType

  /**
   * True if Kotlin can create a single companion object that all requesting compiler plugins share.
   * Metro requests shared companions for source graphs starting with Kotlin 2.5.20-dev-8861.
   */
  @CompatApi(
    since = "2.5.20-dev-8861",
    reason = CompatApi.Reason.COMPAT,
    message = "Older adapters report false because Kotlin cannot share generated companions.",
  )
  public val supportsSharedCompanions: Boolean
    get() = false

  /**
   * Returns an extension that requests a shared companion on each class that [needsCompanion]
   * accepts. Kotlin adds [key] to that companion's origin. Returns null if
   * [supportsSharedCompanions] is false.
   */
  @CompatApi(
    since = "2.5.20-dev-8861",
    reason = CompatApi.Reason.COMPAT,
    message = "Older adapters return null because Kotlin lacks the needsCompanionObject callback.",
  )
  public fun sharedCompanionGenerator(
    key: GeneratedDeclarationKey,
    needsCompanion: (FirSession, FirRegularClassSymbol) -> Boolean,
  ): FirDeclarationGenerationExtension.Factory? = null

  /** The keys of the plugins that requested this shared companion. Empty for other origins. */
  @CompatApi(
    since = "2.5.20-dev-8861",
    reason = CompatApi.Reason.COMPAT,
    message = "Older adapters return an empty set because Kotlin lacks the SharedCompanion origin.",
  )
  public val FirDeclarationOrigin.sharedCompanionKeys: Set<GeneratedDeclarationKey>
    get() = emptySet()
}

private class FactoryData(val factory: CompatContext.Factory) {
  val minVersion = KotlinToolingVersion(factory.minVersion)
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
