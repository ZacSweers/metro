// Copyright (C) 2025 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.gradle

import javax.inject.Inject
import org.gradle.api.Action
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.ProjectLayout
import org.gradle.api.model.ObjectFactory
import org.gradle.api.provider.MapProperty
import org.gradle.api.provider.Property
import org.gradle.api.provider.Provider
import org.gradle.api.provider.ProviderFactory
import org.gradle.api.provider.SetProperty
import org.jetbrains.kotlin.gradle.plugin.KotlinPlatformType
import org.jetbrains.kotlin.tooling.core.KotlinToolingVersion

@MetroExtensionMarker
public abstract class MetroPluginExtension
@Inject
constructor(
  compilerVersion: Provider<KotlinToolingVersion>,
  layout: ProjectLayout,
  objects: ObjectFactory,
  private val providers: ProviderFactory,
) {

  public val interop: InteropHandler = objects.newInstance(InteropHandler::class.java)

  public val compilerOptions: CompilerOptionsHandler =
    objects.newInstance(CompilerOptionsHandler::class.java)

  @ExperimentalMetroGradleApi
  public val hiddenDependencies: HiddenDependenciesHandler =
    objects.newInstance(HiddenDependenciesHandler::class.java).also { hiddenDependencies ->
      hiddenDependencies.checkOnCompile.propertyNameConventionImpl(
        "metro.hiddenDependencies.checkOnCompile",
        false,
        String::toBoolean,
      )
    }

  /** Enables Metro for this project. */
  public val enabled: Property<Boolean> = objects.booleanProperty("metro.enabled", true)

  /**
   * Automatically adds the dependencies required by enabled Metro features.
   *
   * See the
   * [manual dependency setup](https://zacsweers.github.io/metro/latest/installation/#manual-dependency-management)
   * when disabling this.
   */
  public val automaticallyAddRuntimeDependencies: Property<Boolean> =
    objects.booleanProperty("metro.automaticallyAddRuntimeDependencies", true)

  /** Maximum errors to report before exiting IR processing. Default is 20. Must be > 0. */
  public val maxIrErrors: Property<Int> = objects.intProperty("metro.maxIrErrors", 20)

  /**
   * Enables debug logging for this project.
   *
   * Optionally, you can specify a `metro.debug` Gradle property to enable this globally.
   */
  public val debug: Property<Boolean> = objects.booleanProperty("metro.debug", false)

  /**
   * Generates assisted factories automatically for injected constructors with assisted parameters.
   * See the kdoc on `AssistedFactory` for more details.
   */
  @RequiresIdeSupport
  public val generateAssistedFactories: Property<Boolean> =
    objects.booleanProperty("metro.generateAssistedFactories", false)

  /**
   * Enables injection for top-level functions. See the kdoc on `Inject` for more details.
   *
   * This is disabled by default. Kotlin recompiles files with injected top-level functions on
   * incremental builds. Before Kotlin 2.5.20-dev-7612, the default lookup also includes files with
   * `@Inject` on classes, constructors, or members. See
   * https://zacsweers.github.io/metro/latest/performance/#incremental-compilation.
   *
   * **Warnings**
   * - Prior to Kotlin 2.3.20-Beta1, top-level function injection is only compatible with
   *   jvm/android targets.
   * - Prior to Kotlin 2.3.20-Beta1, top-level function injection is not yet compatible with
   *   incremental compilation on any platform
   * - Kotlin/JS supports this with incremental compilation enabled starting in Kotlin 2.3.21-RC and
   *   Kotlin 2.4.0-Beta2. See https://youtrack.jetbrains.com/issue/KT-82395
   */
  @RequiresIdeSupport
  @DelicateMetroGradleApi(
    "Top-level function injection is experimental and does not work yet in all cases. See the kdoc.",
  )
  public val enableTopLevelFunctionInjection: Property<Boolean> =
    objects.booleanProperty().convention(false)

  /**
   * Generates hints that let other modules discover contributions. When disabled, supported Kotlin
   * compilers still use hidden internal functions to track local contributions in incremental
   * builds.
   *
   * This does not have a convention default set here as it actually depends on the platform. You
   * can set a value to force it to one or the other, otherwise if unset it will default to the
   * default for each compilation's platform type.
   */
  public val generateContributionHints: Property<Boolean> = objects.booleanProperty()

  /**
   * Generates contribution hints in FIR. Requires [generateContributionHints] to be true.
   *
   * When unset, the compiler plugin enables this on supported Kotlin versions. Explicit values are
   * forwarded as overrides.
   *
   * This is independent of [generateClassesInIr]. It must remain enabled with contribution hints on
   * Kotlin `2.3.20-Beta1` and newer.
   *
   * For how this affects incremental builds, see
   * https://zacsweers.github.io/metro/latest/performance/#incremental-compilation.
   *
   * **Warnings**
   * - Prior to Kotlin 2.3.20-Beta1, FIR contribution hint generation is only compatible with
   *   jvm/android targets.
   * - Prior to Kotlin 2.3.20-Beta1, FIR contribution hint generation is not yet compatible with
   *   incremental compilation on any platform
   * - Kotlin/JS supports this with incremental compilation enabled starting in Kotlin 2.3.21-RC and
   *   Kotlin 2.4.0-Beta2. See https://youtrack.jetbrains.com/issue/KT-82395
   */
  @ExperimentalMetroGradleApi // Will eventually be the default and removed
  @DelicateMetroGradleApi(
    "FIR contribution hint generation is experimental and does not work yet in all cases. See the kdoc.",
  )
  public val generateContributionHintsInFir: Property<Boolean> = objects.booleanProperty()

  /**
   * Generates metadata-visible hidden class implementations in IR when supported by the Kotlin
   * compiler. FIR declaration shells remain where required by extension-generated contribution
   * hints.
   */
  @ExperimentalMetroGradleApi
  public val generateClassesInIr: Property<Boolean> =
    objects.booleanProperty(
      "metro.generateClassesInIr",
      compilerVersion.map { KotlinVersions.supportsIrClassGeneration(it) },
    )

  /**
   * Allows `@Provides` properties to be private when supported by the Kotlin compiler.
   *
   * Enabled by default on Kotlin 2.4.20-Beta1 and newer. Will eventually be removed after the
   * minimum for metro meets this.
   */
  @ExperimentalMetroGradleApi
  public val enablePrivateProviderProperties: Property<Boolean> =
    objects
      .booleanProperty()
      .convention(compilerVersion.map { KotlinVersions.supportsPrivateProviderProperties(it) })

  /**
   * Sets the platforms for which contribution hints will be generated. If not set, defaults are
   * computed per-platform and per Kotlin version based on known compatible combinations.
   *
   * **Warnings** Prior to Kotlin 2.3.20-Beta1, contribution hint generation is
   * - ...only compatible with jvm/android targets.
   * - ...does not support incremental compilation on any targets.
   *
   * Kotlin/JS supports this with incremental compilation enabled starting in Kotlin 2.3.21-RC and
   * Kotlin 2.4.0-Beta2. See https://youtrack.jetbrains.com/issue/KT-82395
   */
  @ExperimentalMetroGradleApi // This may eventually be removed
  @DelicateMetroGradleApi(
    "Contribution hint generation does not work yet in all platforms on all Kotlin versions. See the kdoc.",
  )
  public val supportedHintContributionPlatforms: SetProperty<KotlinPlatformType> =
    objects
      .setProperty(KotlinPlatformType::class.javaObjectType)
      .convention(
        compilerVersion.map { version ->
          if (KotlinVersions.supportsTopLevelFirGen(version)) {
            // Kotlin 2.3.20, all platforms are supported. JS is further gated on
            // incremental compilation being disabled in MetroGradleSubplugin.
            // https://youtrack.jetbrains.com/issue/KT-82395
            // Older Kotlin Gradle plugins expose values() without an entries getter.
            enumValues<KotlinPlatformType>().toSet()
          } else {
            // Only jvm/android work prior to Kotlin 2.3.20
            setOf(KotlinPlatformType.common, KotlinPlatformType.jvm, KotlinPlatformType.androidJvm)
          }
        },
      )

  /**
   * Maximum statements per init method when chunking field initializers. Default is 25. Must
   * be > 0.
   */
  public val statementsPerInitFun: Property<Int> =
    objects.intProperty("metro.statementsPerInitFun", 25)

  /** Shards generated binding graphs. Enabled by default. */
  public val enableGraphSharding: Property<Boolean> =
    objects.booleanProperty("metro.enableGraphSharding", true)

  /**
   * Target number of binding keys per graph shard when sharding is enabled. Default is 2000. Must
   * be > 0. A cycle can exceed the target because Metro keeps it in one shard.
   */
  public val keysPerGraphShard: Property<Int> = objects.intProperty("metro.keysPerGraphShard", 2000)

  /**
   * Uses SwitchingProviders for deferred class loading. This reduces graph initialization time by
   * deferring bindings' class init until the binding is requested.
   *
   * This is analogous to Dagger's `fastInit` option.
   *
   * Only use this after benchmarking a meaningful improvement, as it comes with the same tradeoffs
   * (always holding a graph instance ref, etc.).
   *
   * Disabled by default.
   */
  public val enableSwitchingProviders: Property<Boolean> =
    objects.booleanProperty("metro.enableSwitchingProviders", false)

  /** Optional binding behavior. Default is [OptionalBindingBehavior.DEFAULT]. */
  public val optionalBindingBehavior: Property<OptionalBindingBehavior> =
    objects
      .property(OptionalBindingBehavior::class.java)
      .convention(OptionalBindingBehavior.DEFAULT)

  /**
   * Severity for public scoped-provider diagnostics. See the kdoc on `Provides` for more details.
   */
  public val publicScopedProviderSeverity: Property<DiagnosticSeverity> =
    objects.enumProperty<DiagnosticSeverity>(
      "publicScopedProviderSeverity",
      DiagnosticSeverity.NONE,
    )

  /**
   * Severity for non-public `@Contributes*` declaration diagnostics. This includes declarations
   * that are `internal`, `private`, `protected`, nested in non-public classes, etc.
   *
   * Note that if the scope argument to the annotation is itself a non-public class, the check will
   * not report, regardless of severity, since the contribution is assumed to be intentionally
   * internal.
   *
   * Disabled by default.
   */
  public val nonPublicContributionSeverity: Property<DiagnosticSeverity> =
    objects.enumProperty<DiagnosticSeverity>(
      "nonPublicContributionSeverity",
      DiagnosticSeverity.NONE,
    )

  /**
   * Enables Kotlin version compatibility checks. Defaults to true or the value of the
   * `metro.version.check` Gradle property.
   */
  public val enableKotlinVersionCompatibilityChecks: Property<Boolean> =
    objects.booleanProperty("metro.version.check", true)

  /**
   * Suggests moving `@Inject`/`@AssistedInject` to the class when it has only one constructor.
   * Enabled by default.
   */
  public val warnOnInjectAnnotationPlacement: Property<Boolean> =
    objects.booleanProperty("metro.warnOnInjectAnnotationPlacement", true)

  /**
   * Severity for interop annotations that use positional arguments instead of named arguments.
   *
   * Disabled by default as this can be quite noisy in a codebase that uses a lot of interop.
   */
  public val interopAnnotationsNamedArgSeverity: Property<DiagnosticSeverity> =
    objects.enumProperty<DiagnosticSeverity>(
      "interopAnnotationsNamedArgSeverity",
      DiagnosticSeverity.NONE,
    )

  /**
   * Severity for unused graph inputs, such as factory parameters and directly included binding
   * containers that are not used by the graph.
   *
   * WARN by default.
   *
   * Note: [DiagnosticSeverity.IDE_WARN] and [DiagnosticSeverity.IDE_ERROR] are **not** supported
   * here because unused-input detection only runs during IR (a CLI-only phase). Attempting to set
   * an IDE-only severity will fail the build with a validation error.
   */
  public val unusedGraphInputsSeverity: Property<DiagnosticSeverity> =
    objects.enumProperty<DiagnosticSeverity>("unusedGraphInputsSeverity", DiagnosticSeverity.WARN)

  /**
   * Severity for keys where more than one generic provider matched and Metro picked the most
   * specific one. This only applies when [enableDerivedBindings] is enabled.
   *
   * NONE by default.
   *
   * Note: [DiagnosticSeverity.IDE_WARN] and [DiagnosticSeverity.IDE_ERROR] are **not** supported
   * here because this check only runs during IR (a CLI-only phase). Attempting to set an IDE-only
   * severity will fail the build with a validation error.
   */
  @ExperimentalMetroGradleApi
  public val derivedBindingOverlapSeverity: Property<DiagnosticSeverity> =
    objects.enumProperty<DiagnosticSeverity>(
      "derivedBindingOverlapSeverity",
      DiagnosticSeverity.NONE,
    )

  /**
   * Severity for a graph extension binding that overrides a binding an ancestor graph already
   * provides. The extension's binding wins under NONE and WARN. ERROR fails the build.
   *
   * Accepts [DiagnosticSeverity.NONE] (the default), [DiagnosticSeverity.WARN], or
   * [DiagnosticSeverity.ERROR].
   */
  @ExperimentalMetroGradleApi
  public val parentBindingOverrideSeverity: Property<DiagnosticSeverity> =
    objects.enumProperty<DiagnosticSeverity>(
      "parentBindingOverrideSeverity",
      DiagnosticSeverity.NONE,
    )

  /**
   * Treats `@Contributes*` annotations, except `@ContributesTo`, as implicit `@Inject` annotations.
   *
   * Enabled by default.
   */
  public val contributesAsInject: Property<Boolean> =
    objects.booleanProperty("metro.contributesAsInject", true)

  /**
   * Checks klib parameter qualifiers.
   *
   * This is automatically enabled for Kotlin versions `[2.3.0, 2.3.20-Beta2)` and disabled
   * otherwise.
   *
   * See https://github.com/ZacSweers/metro/issues/1556 for more information.
   */
  @ExperimentalMetroGradleApi // Will eventually be removed after 2.3.20
  public val enableKlibParamsCheck: Property<Boolean> =
    objects
      .booleanProperty()
      .convention(
        compilerVersion.map {
          it >= KotlinVersions.kotlin230 && it < KotlinVersions.kotlin2320Beta2
        },
      )

  /**
   * Patches klib parameter qualifiers to work around a kotlinc bug. Only applies when
   * [enableKlibParamsCheck] is also enabled.
   *
   * When enabled, Metro will patch the affected parameter qualifiers at compile time and emit a
   * warning instead of an error.
   *
   * See https://github.com/ZacSweers/metro/issues/1556 for more information.
   */
  @ExperimentalMetroGradleApi // Will eventually be removed after 2.3.20
  public val patchKlibParams: Property<Boolean> =
    objects.booleanProperty("metro.patchKlibParams", true)

  /**
   * Enables Metro FIR extensions in the IDE even when the compat layer cannot be determined.
   *
   * This is useful when working with IDE versions where Metro cannot automatically detect the
   * correct compatibility layer.
   *
   * Disabled by default.
   */
  @DangerousMetroGradleApi("This could break analysis in your IDE if you force-enable!")
  public val forceEnableFirInIde: Property<Boolean> =
    objects.booleanProperty("metro.forceEnableFirInIde", false)

  /**
   * Override the Kotlin compiler version Metro operates with.
   *
   * If set, Metro will behave as if running in this Kotlin environment (e.g., "2.3.20-dev-1234").
   * This is useful for testing or working around version detection issues.
   *
   * Null by default (uses the detected runtime Kotlin version).
   */
  @DangerousMetroGradleApi("This could break Metro's compatibility layer!")
  public val compilerVersion: Property<String> = objects.metroProperty("metro.compilerVersion", "")

  /**
   * Compiler version aliases mapping fake IDE versions to their real compiler versions.
   *
   * This is useful for IDE builds (e.g., Android Studio canary) that report a fake Kotlin compiler
   * version. When Metro detects a compiler version that matches an alias key, it will use the
   * corresponding value as the real version.
   *
   * User-defined aliases take priority over built-in aliases.
   *
   * Empty by default.
   */
  public val compilerVersionAliases: MapProperty<String, String> =
    objects.mapProperty(String::class.java, String::class.java).convention(emptyMap())

  /**
   * Treats `() -> T` as a provider type.
   *
   * When enabled, `() -> T` can defer dependency retrieval. Existing `Provider<T>` values also work
   * on JVM, Native, and Wasm because `Provider<T>` implements `() -> T` on those platforms.
   *
   * Note: On JS, `Provider<T>` does not implement `() -> T`, so an ad-hoc wrapping lambda is
   * generated.
   *
   * Enabled by default.
   */
  public val enableFunctionProviders: Property<Boolean> =
    objects.booleanProperty("metro.enableFunctionProviders", true)

  /**
   * Severity for desugared `Provider<T>` function types. Prefer `() -> T`.
   *
   * Only applies when [enableFunctionProviders] is enabled; treated as [DiagnosticSeverity.NONE]
   * otherwise.
   *
   * `WARN` by default.
   */
  public val desugaredProviderSeverity: Property<DiagnosticSeverity> =
    objects.enumProperty<DiagnosticSeverity>("desugaredProviderSeverity", DiagnosticSeverity.WARN)

  /**
   * Build-output rendering mode for diagnostics. See the docs on [DiagnosticsRenderMode] for
   * details.
   *
   * The compiler only ever receives a concrete `PLAIN`/`RICH` value, [DiagnosticsRenderMode.AUTO]
   * resolves to one of them.
   */
  @ExperimentalMetroGradleApi
  public val diagnosticsRenderMode: Property<DiagnosticsRenderMode> =
    objects.enumProperty<DiagnosticsRenderMode>("diagnosticsRenderMode", DiagnosticsRenderMode.AUTO)

  /**
   * Treats `java.lang.Class` and `kotlin.reflect.KClass` as interchangeable in multibinding map key
   * types, matching Kotlin's own annotation compilation behavior. This only applies to map keys
   * because these are the only scenario where annotation arguments are materialized into
   * non-annotation code (i.e. `@ClassKey(Foo::class) -> Map<Class<*>, V>`).
   *
   * Disabled by default because this is purely for annotations interop and potentially comes at
   * some runtime overhead cost to interop since `KClass` types are still used under the hood and
   * must be mapped in some cases. It's recommended to migrate these to `KClass` and call `.java`
   * where necessary if possible.
   */
  public val enableKClassToClassMapKeyInterop: Property<Boolean> =
    objects.booleanProperty("metro.enableKClassToClassMapKeyInterop", false)

  /**
   * Generates top-level contribution provider classes with `@Provides` functions instead of nested
   * binding containers with `@Binds` callables for `@ContributesBinding`, `@ContributesIntoSet`,
   * and `@ContributesIntoMap`.
   *
   * This works by wholly encapsulating the injected class behind a `@Provides` declaration, which
   * hides it from the graph and only exposes the bound type.
   *
   * A side benefit of this is that this allows implementation classes to remain `internal` since
   * the generated provider directly constructs them (which in turn allows for finer-grained IC).
   *
   * Disabled by default.
   */
  public val generateContributionProviders: Property<Boolean> =
    objects.booleanProperty("metro.generateContributionProviders", false)

  /**
   * Generates Metro-native Circuit bindings. Metro generates `Ui.Factory`, `Presenter.Factory`,
   * `SubUiFactory`, and `SubPresenterFactory` implementations for `@CircuitInject` and
   * `@SubCircuitInject` declarations.
   *
   * With Circuit 0.36.0 or newer, Metro also generates `CircuitSerializerRegistration` set
   * contributions for `@CircuitSerializable` types when the `circuit-serialization` artifact and
   * kotlinx-serialization compiler plugin are present.
   *
   * Note this will eventually move to a separate plugin.
   *
   * Disabled by default.
   */
  @ExperimentalMetroGradleApi
  public val enableCircuitCodegen: Property<Boolean> =
    objects.booleanProperty("metro.enableCircuitCodegen", false)

  /**
   * Enables bytecode/IR tracing for binding injections using androidx.tracing.
   *
   * Disabled by default.
   */
  @ExperimentalMetroGradleApi
  public val enableRuntimeTracing: Property<Boolean> =
    objects.booleanProperty("metro.enableRuntimeTracing", false)

  /**
   * Enables experimental suspend `@Provides` functions, graph accessors, and provider types.
   *
   * When automatic runtime dependencies are enabled, this also adds Metro's `runtime-coroutines`
   * artifact.
   *
   * Disabled by default.
   */
  @ExperimentalMetroGradleApi
  public val enableSuspendProviders: Property<Boolean> =
    objects.booleanProperty("metro.enableSuspendProviders", false)

  /**
   * Enables experimental derived bindings. These allow type parameters on `@Provides` and `@Binds`
   * functions. Metro resolves them for each requested key.
   *
   * Disabled by default.
   */
  @ExperimentalMetroGradleApi
  public val enableDerivedBindings: Property<Boolean> =
    objects.booleanProperty("metro.enableDerivedBindings", false)

  /**
   * Configures Metro options for misc compiler options that don't necessarily warrant dedicated API
   * controls.
   */
  public fun compilerOptions(action: Action<CompilerOptionsHandler>) {
    action.execute(compilerOptions)
  }

  @MetroExtensionMarker
  public abstract class CompilerOptionsHandler @Inject constructor(objects: ObjectFactory) {
    public val rawOptions: MapProperty<String, String> =
      objects.mapProperty(String::class.java, String::class.java)

    /** Puts a given [key] with [value] in [rawOptions]. */
    public fun put(key: String, value: String) {
      rawOptions.put(key, value)
    }

    /** Puts a given [key] with [value] in [rawOptions]. */
    public fun put(key: String, value: Provider<String>) {
      rawOptions.put(key, value)
    }

    /** Puts a given [key] with [value] in [rawOptions]. */
    public fun put(key: String, value: Boolean) {
      rawOptions.put(key, value.toString())
    }

    /** Enables a given [key] as a boolean flag in [rawOptions] */
    public fun enable(key: String) {
      rawOptions.put(key, "true")
    }

    /** Disables a given [key] as a boolean flag in [rawOptions] */
    public fun disable(key: String) {
      rawOptions.put(key, "false")
    }

    /** Puts a given diagnostic option [key] with [severity] in [rawOptions]. */
    public fun put(key: String, severity: DiagnosticSeverity) {
      rawOptions.put(key, severity.name)
    }
  }

  /**
   * If set, the Metro compiler will dump verbose report diagnostics about resolved dependency
   * graphs to the given destination. Outputs are per-compilation granularity (i.e.
   * `build/metro/main/...`).
   *
   * This behaves similar to the compose-compiler's option of the same name.
   *
   * This also enables report tasks for each compilation. For example,
   * `generateInternalDebugMetroGraphMetadata` combines graph JSON for Android's `internalDebug`
   * compilation. Task names include the capitalized target and compilation names. A blank target
   * name is omitted. Reports are written under `build/reports/metro/{target}/{compilation}/`.
   *
   * This enables a nontrivial amount of logging and overhead and should only be used for debugging.
   *
   * Optionally, you can specify a `metro.reportsDestination` Gradle property whose value is a
   * _relative_ path from the project's **build** directory.
   */
  @DelicateMetroGradleApi(
    "This should only be used for debugging purposes and is not intended to be always enabled.",
  )
  public val reportsDestination: DirectoryProperty =
    objects
      .directoryProperty()
      .convention(
        providers.gradleProperty("metro.reportsDestination").flatMap {
          layout.buildDirectory.dir(it)
        },
      )

  /**
   * If set, the Metro compiler will dump compiler trace information to the given destination.
   * Outputs are per-compilation granularity (i.e. `build/metro-traces/main/...`).
   *
   * Unlike [reportsDestination], this is designed for low-overhead performance tracing and can be
   * used in realistic scenarios without significantly impacting compilation performance.
   *
   * Optionally, you can specify a `metro.traceDestination` Gradle property whose value is a
   * _relative_ path from the project's **build** directory.
   */
  public val traceDestination: DirectoryProperty =
    objects
      .directoryProperty()
      .convention(
        providers.gradleProperty("metro.traceDestination").flatMap {
          layout.buildDirectory.dir(it)
        },
      )

  /** Configures hidden-dependency checks. */
  @ExperimentalMetroGradleApi
  public fun hiddenDependencies(action: Action<HiddenDependenciesHandler>) {
    action.execute(hiddenDependencies)
  }

  @MetroExtensionMarker
  @ExperimentalMetroGradleApi
  public abstract class HiddenDependenciesHandler @Inject constructor(objects: ObjectFactory) {
    /**
     * Limits hidden-dependency checks to contributions for these scopes. Use Kotlin ClassId strings
     * such as `com/example/AppScope` or `com/example/Scopes.User`.
     *
     * An empty set checks every hint. Checks run when explicitly requested or when [checkOnCompile]
     * is enabled. JVM and Android compilations support them, including those in multiplatform
     * projects.
     *
     * Hilt metadata is checked when Hilt interop is enabled. Hilt markers match a standard
     * component's canonical scope, such as `javax/inject/Singleton`. They also match the
     * component's own ClassId.
     */
    public val scopes: SetProperty<String> =
      objects.setProperty(String::class.java).convention(emptySet())

    /**
     * Runs each hidden-dependency check as a finalizer of its Kotlin compilation task, including
     * when compilation fails. Supported for JVM and Android compilations, including those in
     * multiplatform projects.
     *
     * Disabled by default. This may be enabled by default in a future release.
     *
     * Optionally, set the `metro.hiddenDependencies.checkOnCompile` Gradle property to enable this
     * globally.
     */
    public abstract val checkOnCompile: Property<Boolean>
  }

  /**
   * Configures interop to support in generated code, usually from another DI framework.
   *
   * This is primarily for supplying custom annotations and custom runtime intrinsic types (i.e.
   * `Provider`).
   *
   * Note that the format of the class IDs should be in the Kotlin compiler `ClassId` format, e.g.
   * `kotlin/collections/Map.Entry`.
   */
  public fun interop(action: Action<InteropHandler>) {
    action.execute(interop)
  }

  @MetroExtensionMarker
  public abstract class InteropHandler @Inject constructor(objects: ObjectFactory) {
    public abstract val enableDaggerRuntimeInterop: Property<Boolean>
    public abstract val enableGuiceRuntimeInterop: Property<Boolean>

    @ExperimentalMetroGradleApi
    public val hilt: HiltHandler = objects.newInstance(HiltHandler::class.java)

    @OptIn(ExperimentalMetroGradleApi::class) private val hiltEnabled = hilt.enabled

    init {
      enableDaggerRuntimeInterop.convention(hiltEnabled)
    }

    // Interop mode flags
    public val includeJavaxAnnotations: Property<Boolean> =
      objects.property(Boolean::class.java).convention(hiltEnabled)
    public val includeJakartaAnnotations: Property<Boolean> =
      objects.property(Boolean::class.java).convention(hiltEnabled)
    public val includeDaggerAnnotations: Property<Boolean> =
      objects.property(Boolean::class.java).convention(hiltEnabled)
    public val includeKotlinInjectAnnotations: Property<Boolean> =
      objects.property(Boolean::class.java).convention(false)
    public val includeAnvilAnnotations: Property<Boolean> =
      objects.property(Boolean::class.java).convention(false)
    public val includeKotlinInjectAnvilAnnotations: Property<Boolean> =
      objects.property(Boolean::class.java).convention(false)
    public val includeGuiceAnnotations: Property<Boolean> =
      objects.property(Boolean::class.java).convention(false)

    @ExperimentalMetroGradleApi
    @Deprecated("Use hilt { enabled.set(...) }.", ReplaceWith("hilt.enabled"))
    public val includeHiltAnnotations: Property<Boolean>
      get() = hilt.enabled

    // Intrinsics
    public val provider: SetProperty<String> = objects.setProperty(String::class.java)
    public val lazy: SetProperty<String> = objects.setProperty(String::class.java)

    // Annotations
    public val assisted: SetProperty<String> = objects.setProperty(String::class.java)
    public val assistedFactory: SetProperty<String> = objects.setProperty(String::class.java)
    public val assistedInject: SetProperty<String> = objects.setProperty(String::class.java)
    public val binds: SetProperty<String> = objects.setProperty(String::class.java)
    public val contributesTo: SetProperty<String> = objects.setProperty(String::class.java)
    public val contributesBinding: SetProperty<String> = objects.setProperty(String::class.java)
    public val contributesIntoSet: SetProperty<String> = objects.setProperty(String::class.java)
    public val elementsIntoSet: SetProperty<String> = objects.setProperty(String::class.java)
    public val dependencyGraph: SetProperty<String> = objects.setProperty(String::class.java)
    public val dependencyGraphFactory: SetProperty<String> = objects.setProperty(String::class.java)
    public val graphExtension: SetProperty<String> = objects.setProperty(String::class.java)
    public val graphExtensionFactory: SetProperty<String> = objects.setProperty(String::class.java)
    public val inject: SetProperty<String> = objects.setProperty(String::class.java)
    public val intoMap: SetProperty<String> = objects.setProperty(String::class.java)
    public val intoSet: SetProperty<String> = objects.setProperty(String::class.java)
    public val mapKey: SetProperty<String> = objects.setProperty(String::class.java)
    public val multibinds: SetProperty<String> = objects.setProperty(String::class.java)
    public val provides: SetProperty<String> = objects.setProperty(String::class.java)
    public val qualifier: SetProperty<String> = objects.setProperty(String::class.java)
    public val scope: SetProperty<String> = objects.setProperty(String::class.java)
    public val bindingContainer: SetProperty<String> = objects.setProperty(String::class.java)
    public val origin: SetProperty<String> = objects.setProperty(String::class.java)
    public val optionalBinding: SetProperty<String> = objects.setProperty(String::class.java)

    // Interop markers
    public val enableDaggerAnvilInterop: Property<Boolean> = objects.property(Boolean::class.java)

    /** Recognizes javax.inject annotations. */
    public fun includeJavax() {
      includeJavaxAnnotations.set(true)
    }

    /** Recognizes jakarta.inject annotations. */
    public fun includeJakarta() {
      includeJakartaAnnotations.set(true)
    }

    /** Recognizes Dagger annotations. */
    public fun includeDagger(includeJavax: Boolean = true, includeJakarta: Boolean = true) {
      enableDaggerRuntimeInterop.set(true)
      includeDaggerAnnotations.set(true)
      if (!includeJavax && !includeJakarta) {
        System.err.println(
          "At least one of metro.interop.includeDagger.includeJavax or metro.interop.includeDagger.includeJakarta should be true",
        )
      }
      if (includeJavax) {
        includeJavax()
      }
      if (includeJakarta) {
        includeJakarta()
      }
    }

    /** Recognizes kotlin-inject annotations. */
    public fun includeKotlinInject() {
      includeKotlinInjectAnnotations.set(true)
    }

    /** Recognizes Anvil annotations for Dagger. */
    @JvmOverloads
    public fun includeAnvilForDagger(includeJavax: Boolean = true, includeJakarta: Boolean = true) {
      enableDaggerAnvilInterop.set(true)
      includeAnvilAnnotations.set(true)
      includeDagger(includeJavax, includeJakarta)
    }

    /** Recognizes Anvil annotations for kotlin-inject. */
    public fun includeAnvilForKotlinInject() {
      includeKotlinInject()
      includeKotlinInjectAnvilAnnotations.set(true)
    }

    /**
     * Recognizes Hilt `@InstallIn` / `@EntryPoint` interop. Hilt `@Module`s are also Dagger
     * `@Module`s, so this implicitly enables Dagger annotation interop.
     */
    @ExperimentalMetroGradleApi
    @Deprecated("Use hilt {}.", ReplaceWith("hilt(includeJavax, includeJakarta) {}"))
    @JvmOverloads
    public fun includeHilt(includeJavax: Boolean = true, includeJakarta: Boolean = true) {
      hilt(includeJavax, includeJakarta) { it.enabled.set(true) }
    }

    /**
     * Enables Hilt and Dagger interop. By default Gradle caches a summary of the Hilt metadata in
     * each dependency. Use [HiltHandler.declarations] to select upstream declarations by name.
     */
    @ExperimentalMetroGradleApi
    @JvmOverloads
    public fun hilt(
      includeJavax: Boolean = true,
      includeJakarta: Boolean = true,
      action: Action<HiltHandler>,
    ) {
      hilt.enabled.convention(true)

      // Explicit inject and Dagger settings take precedence over Hilt's defaults.
      if (!includeJavax) {
        includeJavaxAnnotations.convention(false)
      }
      if (!includeJakarta) {
        includeJakartaAnnotations.convention(false)
      }

      action.execute(hilt)
    }

    /** Recognizes Guice annotations. */
    public fun includeGuice() {
      enableGuiceRuntimeInterop.set(true)
      includeGuiceAnnotations.set(true)
    }
  }

  @ExperimentalMetroGradleApi
  @MetroExtensionMarker
  public abstract class HiltHandler @Inject constructor(objects: ObjectFactory) {
    /** Calling `hilt {}` enables interop unless you explicitly disable it. */
    public val enabled: Property<Boolean> = objects.property(Boolean::class.java).convention(false)

    /**
     * Enables automatic discovery of upstream Hilt metadata using cacheable artifact transforms.
     * Disable this to use only [declarations], local declarations and Metro contribution hints.
     */
    public val enableArtifactTransforms: Property<Boolean> =
      objects.property(Boolean::class.java).convention(true)

    internal val names: SetProperty<String> = objects.setProperty(String::class.java)
    internal val automaticDiscovery: Property<Boolean> =
      objects.property(Boolean::class.java).convention(enableArtifactTransforms)

    /**
     * Limits upstream Hilt metadata to these fully qualified source names. Use dots for nested
     * classes, for example `com.example.Outer.EntryPoint`. Metro derives generated names itself.
     *
     * Calls accumulate and bypass artifact transforms. Pass no names to start with an empty list.
     * Local declarations and Metro contribution hints are always discovered separately.
     */
    public fun declarations(vararg names: String) {
      for (name in names) {
        require(name.split('.').all { it.isNotBlank() } && '.' in name) {
          "Expected a fully qualified Hilt declaration name, got '$name'."
        }
        require(':' !in name && '/' !in name) {
          "Use dots to separate packages and nested classes in Hilt declaration '$name'."
        }
      }

      // Calling declarations() without arguments still selects explicit discovery.
      automaticDiscovery.set(false)
      this.names.addAll(*names)
    }
  }

  private fun ObjectFactory.booleanProperty(): Property<Boolean> {
    return property(Boolean::class.java)
  }

  private fun ObjectFactory.booleanProperty(
    name: String,
    defaultValue: Boolean,
  ): Property<Boolean> {
    return booleanProperty().propertyNameConventionImpl(name, defaultValue, String::toBoolean)
  }

  private fun ObjectFactory.booleanProperty(
    name: String,
    defaultValue: Provider<Boolean>,
  ): Property<Boolean> {
    return booleanProperty().propertyNameConventionImpl(name, defaultValue, String::toBoolean)
  }

  private fun ObjectFactory.intProperty(name: String, defaultValue: Int): Property<Int> {
    return property(Int::class.java).propertyNameConventionImpl(name, defaultValue, String::toInt)
  }

  private inline fun <reified T : Enum<T>> ObjectFactory.enumProperty(
    name: String,
    defaultValue: T,
  ): Property<T> {
    return property(T::class.java).propertyNameConventionImpl(name, defaultValue) { value ->
      enumValues<T>().find { it.name.equals(value, ignoreCase = true) }
        ?: error(
          "Value '$value' is not a valid input for metro.$name. Allowed values: ${enumValues<T>().joinToString { it.name }}",
        )
    }
  }

  private fun ObjectFactory.metroProperty(name: String, defaultValue: String): Property<String> {
    return property(String::class.java)
      .convention(
        providers.gradleProperty(name).orElse(providers.systemProperty(name)).orElse(defaultValue),
      )
  }

  private fun <T : Any> Property<T>.propertyNameConventionImpl(
    propertyName: String,
    defaultValue: T,
    mapper: (String) -> T,
  ): Property<T> {
    return propertyNameConventionImpl(
      propertyName,
      providers.provider { defaultValue },
      mapper,
    )
  }

  private fun <T : Any> Property<T>.propertyNameConventionImpl(
    propertyName: String,
    defaultValue: Provider<T>,
    mapper: (String) -> T,
  ): Property<T> {
    return convention(
      providers
        .gradleProperty(propertyName)
        .orElse(providers.systemProperty(propertyName))
        .map(mapper)
        .orElse(defaultValue),
    )
  }
}
