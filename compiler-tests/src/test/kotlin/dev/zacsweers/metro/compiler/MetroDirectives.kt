// Copyright (C) 2025 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler

import java.util.EnumSet
import java.util.Locale
import org.jetbrains.kotlin.cli.common.messages.CompilerMessageSeverity
import org.jetbrains.kotlin.test.directives.model.DirectiveApplicability
import org.jetbrains.kotlin.test.directives.model.RegisteredDirectives
import org.jetbrains.kotlin.test.directives.model.SimpleDirectivesContainer

object MetroDirectives : SimpleDirectivesContainer() {
  val METRO_IGNORE by directive("Skip this fixture on every backend.")
  val METRO_JVM_ONLY by directive("Runs this test only against the JVM backend")
  val EXPECT_METRO_COLLECTOR_WARNING by
    stringDirective(
      "Expected warning reported by Metro's message collector without a source location.",
      applicability = DirectiveApplicability.Module,
    )
  val DISABLE_METRO by directive("Disables metro entirely on this module compilation if present.")
  val COMPILER_VERSION by stringDirective("Target kotlin compiler version, if any")
  val MIN_COMPILER_VERSION by stringDirective("Minimum kotlin compiler version (inclusive), if any")
  val MIN_JS_COMPILER_VERSION by
    stringDirective("Minimum Kotlin compiler version for the JS backend (inclusive), if any")
  val MAX_COMPILER_VERSION by stringDirective("Maximum kotlin compiler version (inclusive), if any")
  val COMPANION_MODE by
    enumDirective<CompanionMode>(
      "Controls generated graph creators and factory/injector helpers.",
      applicability = DirectiveApplicability.Module,
    )
  val GENERATE_ASSISTED_FACTORIES by directive("Enable assisted factories generation.")
  val ENABLE_TOP_LEVEL_FUNCTION_INJECTION by directive("Enable top-level function injection.")
  val FUNCTION_INJECT_ANNOTATIONS_OVERRIDE by
    valueDirective(
      "Override the annotations that enable function injection. Use two quotes for an empty override.",
    ) {
      it.removeSurrounding("\"")
    }
  val ENABLE_FUNCTION_PROVIDERS by
    valueDirective("Enable or disable function types as provider types.") { it.toBooleanStrict() }
  val WARN_ON_INJECT_ANNOTATION_PLACEMENT by
    valueDirective("Enable or disable warnings about where to place @Inject.") {
      it.toBooleanStrict()
    }
  val FIX_EMPTY_SMAP_RANGES by directive("Enable the workaround for empty JVM SMAP ranges.")
  val GENERATE_CONTRIBUTION_HINTS by
    valueDirective("Generate contribution hints.") { it.toBooleanStrict() }
  val GENERATE_CONTRIBUTION_HINTS_IN_FIR by directive("Generate contribution hints in FIR.")
  val GENERATE_CLASSES_IN_IR by
    valueDirective("Enable/disable generation of metadata-visible hidden classes in IR.") {
      it.toBooleanStrict()
    }
  val OMIT_REDUNDANT_MIRRORS by
    valueDirective("Omit redundant generated declaration mirrors.") { it.toBooleanStrict() }
  val ENABLE_PRIVATE_PROVIDER_PROPERTIES by
    directive("Enable private @Provides properties and their property mirrors.")
  val PUBLIC_SCOPED_PROVIDER_SEVERITY by
    enumDirective<MetroOptions.DiagnosticSeverity>(
      "Control diagnostic severity reporting of public scoped providers.",
    )
  val SHRINK_UNUSED_BINDINGS by
    valueDirective("Enable/disable shrinking of unused bindings.") { it.toBooleanStrict() }
  val STATEMENTS_PER_INIT_FUN by
    valueDirective("Maximum statements per init function when chunking is enabled.") { it.toInt() }
  val ENABLE_GRAPH_SHARDING by
    valueDirective("Enable/disable graph sharding of binding graphs.") { it.toBooleanStrict() }
  val KEYS_PER_GRAPH_SHARD by
    valueDirective("Maximum number of binding keys per graph shard when sharding is enabled.") {
      it.toInt()
    }
  val MEMBER_NAMING_STRATEGY by
    enumDirective<MemberNamingStrategy>(
      "Strategy for naming generated provider/instance/factory members.",
    )
  val MERGED_SUPERTYPE_CHUNK_SIZE by
    valueDirective(
      "Maximum number of contribution supertypes per chunk when merging contributions in IR. 0 disables chunking.",
    ) {
      it.toInt()
    }
  val FUNCTION_CHUNKING_FACTOR by
    stringDirective("Scale the limits Metro uses to split generated functions.")
  val MAX_INLINE_BINDING_SIZE by stringDirective("Maximum number of calls per binding expression.")
  val MULTIBINDING_CHUNK_SIZE by
    valueDirective(
      "Maximum number of entries per multibinding helper. Values below 2 disable chunking.",
    ) {
      it.toInt()
    }
  val MULTIBINDING_GETTER_THRESHOLD by
    valueDirective(
      "Multibindings with more contributions than this keep their own getter even with one reader.",
    ) {
      it.toInt()
    }
  val FORCE_PROVIDER_GETTERS by
    valueDirective("Use getters for unscoped providers and provider conversions.") {
      it.toBooleanStrict()
    }
  internal val SWITCHING_PROVIDER_TEST_MODE by
    enumDirective<IndexedBindingCacheMode>(
      "The cache mode this suite uses for TEST_SWITCHING_PROVIDER_MODES.",
    )
  internal val SWITCHING_PROVIDER_TESTS_ONLY by
    directive("Only run fixtures that opt in to TEST_SWITCHING_PROVIDER_MODES.")
  val TEST_SWITCHING_PROVIDER_MODES by
    directive("Run this fixture with switching providers in all three indexed cache modes.")
  val EXPECT_INDEXED_PROVIDER_SLOTS by
    directive("Only provider slots reach the cache threshold in this fixture.")
  val EXPECT_MIXED_INDEXED_SLOTS by
    directive("Both value and provider slots reach the cache threshold in this fixture.")
  val ENABLE_SWITCHING_PROVIDERS by
    valueDirective("Enable SwitchingProviders for deferred class loading.") { it.toBooleanStrict() }
  val INDEXED_BINDING_CACHE by
    enumDirective<IndexedBindingCacheMode>("Choose which scoped bindings can use indexed caching.")
  val INDEXED_BINDING_CACHE_THRESHOLD by
    valueDirective("Minimum number of eligible bindings per indexed cache group.") { it.toInt() }
  val ENABLE_FULL_BINDING_GRAPH_VALIDATION by
    directive(
      "Enable/disable full binding graph validation of binds and provides declarations even if they are unused.",
    )
  val ENABLE_GRAPH_IMPL_CLASS_AS_RETURN_TYPE by
    directive(
      "If true changes the return type of generated Graph Factories from the declared interface type to the generated Metro graph type. This is helpful for Dagger/Anvil interop.",
    )
  val MAX_IR_ERRORS_COUNT by
    valueDirective(
      "Maximum number of errors to report before exiting IR processing. Default is 20, must be > 0.",
    ) {
      it.toInt()
    }
  val OPTIONAL_DEPENDENCY_BEHAVIOR by
    enumDirective<OptionalBindingBehavior>(
      "Controls the behavior of optional dependencies on a per-compilation basis.",
    )
  val DIAGNOSTICS_RENDER_MODE by
    enumDirective<DiagnosticsRenderMode>(
      "Render mode for diagnostics. RICH output is asserted against .rich golden files with ANSI codes escaped.",
    )
  val INTEROP_ANNOTATIONS_NAMED_ARG_SEVERITY by
    enumDirective<MetroOptions.DiagnosticSeverity>(
      "Control diagnostic severity reporting of interop annotations using positional arguments instead of named arguments.",
    )
  val NON_PUBLIC_CONTRIBUTION_SEVERITY by
    enumDirective<MetroOptions.DiagnosticSeverity>(
      "Control diagnostic severity reporting of @Contributes*-annotated declarations that are non-public.",
    )
  val UNUSED_GRAPH_INPUTS_SEVERITY by
    enumDirective<MetroOptions.DiagnosticSeverity>(
      "Control diagnostic severity reporting of unused graph inputs (factory parameters that are not used by the graph).",
    )
  val DERIVED_BINDING_OVERLAP_SEVERITY by
    enumDirective<MetroOptions.DiagnosticSeverity>(
      "Control diagnostic severity reporting of keys where more than one generic provider matched and Metro picked the most specific one.",
    )
  val PARENT_BINDING_OVERRIDE_SEVERITY by
    enumDirective<MetroOptions.DiagnosticSeverity>(
      "Control diagnostic severity reporting of graph extension bindings that override a binding an ancestor graph already provides.",
    )
  val DIAGNOSTIC_LEVEL by
    valueDirective(
      "Overrides the severity of a Metro diagnostic, like `DIAGNOSTIC_NAME:warning`. Can be repeated.",
      parser = ::parseDiagnosticLevel,
    )
  val CONTRIBUTES_AS_INJECT by
    directive(
      "If enabled, treats `@Contributes*` annotations (except ContributesTo) as implicit `@Inject` annotations.",
    )
  val PARALLEL_THREADS by
    valueDirective("Number of threads to use for parallel Metro processing.") { it.toInt() }
  val ENABLE_PROVIDER_INLINING by
    valueDirective("Enable/disable provider body inlining.") { it.toBooleanStrict() }
  val ENABLE_SUSPEND_PROVIDERS by
    directive(
      "Enable experimental suspend provider support and add Metro's runtime-coroutines artifact.",
    )
  val WITH_RUNTIME_COROUTINES by
    directive("Add Metro's runtime-coroutines artifact when suspend providers are disabled.")
  val WITHOUT_RUNTIME_COROUTINES by
    directive("Do not add Metro's runtime-coroutines artifact when suspend providers are enabled.")
  val ENABLE_DERIVED_BINDINGS by
    directive(
      "Enable experimental derived bindings from generic `@Provides` and `@Binds` functions.",
    )
  val DESUGARED_PROVIDER_SEVERITY by
    enumDirective<MetroOptions.DiagnosticSeverity>(
      "Control diagnostic severity reporting of uses of the desugared `Provider<T>` form. Prefer the function syntax form `() -> T` instead.",
    )
  val ENABLE_KCLASS_TO_CLASS_INTEROP by
    directive("Enable KClass/Class interop for multibinding map keys.")
  val GENERATE_CONTRIBUTION_PROVIDERS by
    valueDirective(
      "Generate top-level contribution provider classes with @Provides functions instead of nested @Binds interfaces.",
    ) {
      it.toBooleanStrict()
    }
  // Dependency directives.
  val WITH_ANVIL by directive("Enable Anvil annotations and Dagger interop.")
  val ENABLE_ANVIL_INTEROP by
    valueDirective(
      "Enable or disable Anvil interoperability.",
      applicability = DirectiveApplicability.Module,
    ) {
      it.toBooleanStrict()
    }
  val WITH_KI_ANVIL by
    directive("Add kotlin-inject-nnvil as dependency and configure custom annotations.")
  val WITH_DAGGER by directive("Alias for ENABLE_DAGGER_INTEROP.")
  val ENABLE_DAGGER_INTEROP by directive("Enable Dagger annotations and runtime interop.")
  val ENABLE_DAGGER_KSP by
    directive(
      "Run Dagger KSP processors and enable Dagger interop.",
    )
  val ENABLE_ANVIL_KSP by
    directive(
      "Run Anvil KSP processors and enable Anvil and Dagger interop.",
    )
  val GUICE_ANNOTATIONS by directive("Alias for ENABLE_GUICE_INTEROP.")
  val ENABLE_GUICE_INTEROP by
    directive(
      "Enable Guice annotations and runtime interop.",
    )

  // Anvil KSP options
  val ANVIL_GENERATE_DAGGER_FACTORIES by
    valueDirective("Enable/disable generation of Dagger factories in Anvil KSP.") {
      it.toBooleanStrict()
    }
  val ANVIL_GENERATE_DAGGER_FACTORIES_ONLY by
    valueDirective(
      "Enable/disable generating only Dagger factories in Anvil KSP, skip component merging. Default is true.",
    ) {
      it.toBooleanStrict()
    }
  val ANVIL_DISABLE_COMPONENT_MERGING by
    valueDirective("Enable/disable component merging in Anvil KSP.") { it.toBooleanStrict() }
  val ANVIL_EXTRA_CONTRIBUTING_ANNOTATIONS by
    stringDirective(
      "Colon-separated list of extra contributing annotations for Anvil KSP. Example: 'com.example.MyAnnotation:com.example.OtherAnnotation'.",
    )
  val KSP_LOG_SEVERITY by
    valueDirective("KSP logging directive.") { value ->
      when (val upper = value.uppercase(Locale.US)) {
        "VERBOSE" ->
          EnumSet.range(CompilerMessageSeverity.EXCEPTION, CompilerMessageSeverity.LOGGING)
        else -> EnumSet.of(CompilerMessageSeverity.valueOf(upper))
      }
    }
  val REPORTS_DESTINATION by
    stringDirective("Relative path for reports within each module's temporary directory.")
  val CHECK_REPORTS by
    stringDirective(
      "Compare a report with its golden. The last module requesting the report owns the check.",
    )
  val NORMALIZE_REPORT_SOURCE_LOCATIONS by
    directive("Removes source-location fields from JSON reports before comparison.")
  val TRACE_DESTINATION by
    stringDirective(
      "Relative path to a directory to dump Metro trace files. Example: 'metro/traces'.",
    )
  val ENABLE_RUNTIME_TRACING by
    directive("Enables bytecode/IR tracing for binding injections using androidx.tracing.")
  val CHECK_TRACES by
    directive(
      "Verifies that Metro trace files were generated and follow the expected naming pattern. " +
        "Verification runs inside MetroReportsChecker.",
    )
  val ENABLE_SERIALIZATION by directive("Enables the kotlinx-serialization compiler plugin.")
  val WITH_INDEPENDENT_GRAPH_PLUGIN by
    directive("Register the sample graph generator outside Metro's composite.")
  val WITH_INDEPENDENT_GRAPH_EXTENSION_PLUGIN by
    directive("Register the sample graph extension generator outside Metro's composite.")
  val WITH_SAMPLE_EXTENSIONS by directive("Load the sample Metro compiler extensions in api/.")
  val ENABLE_CIRCUIT by directive("Enables Circuit code gen.")
  val WITH_HILT by directive("Add Hilt-core as dependency.")
  val ENABLE_HILT_INTEROP by
    directive("Enable Hilt @InstallIn/@AggregatedDeps interop and Dagger interop.")
  val HILT_DECLARATION by stringDirective("Select an upstream Hilt module or entry point by name.")
  val ENABLE_HILT_KSP by
    directive(
      "Enable Hilt's KSP processors. Implicitly applies WITH_HILT and ENABLE_DAGGER_KSP since " +
        "Hilt's processors require Dagger's per-@Provides factory classes to be generated in the " +
        "same KSP round.",
    )
  val METRO_DUMP_KT_IR by
    directive("Like DUMP_KT_IR but uses betterDumpKotlinLike() for nested class name rendering.")
  val METRO_DUMP_FUNCTION_EXPRESSION_TYPES by
    directive("Append function expression types to the Kotlin IR dump.")
  val MAX_GENERATED_CLASS_NAME_LENGTH by
    valueDirective("Maximum UTF-8 byte length of a generated binary class basename.") {
      it.toInt()
    }

  internal fun switchingProviderTestMode(
    directives: RegisteredDirectives,
  ): IndexedBindingCacheMode =
    directives[SWITCHING_PROVIDER_TEST_MODE].lastOrNull() ?: IndexedBindingCacheMode.NONE

  /** JS diagnostics skip fixtures that need any of the JVM interop libraries. */
  fun needsJvmInteropLibraries(directives: RegisteredDirectives): Boolean {
    val needsDagger = enableDaggerInterop(directives) || enableHilt(directives)
    val needsOtherLibraries = enableGuiceInterop(directives) || WITH_KI_ANVIL in directives
    return needsDagger || needsOtherLibraries
  }

  fun enableAnvilAnnotations(directives: RegisteredDirectives): Boolean {
    return WITH_ANVIL in directives || enableAnvilKsp(directives)
  }

  fun enableHilt(directives: RegisteredDirectives): Boolean {
    return WITH_HILT in directives ||
      ENABLE_HILT_INTEROP in directives ||
      ENABLE_HILT_KSP in directives
  }

  fun enableHiltKsp(directives: RegisteredDirectives): Boolean {
    return ENABLE_HILT_KSP in directives
  }

  /** Anvil and Hilt annotation helpers also enable Dagger's runtime bridge. */
  fun enableDaggerInterop(directives: RegisteredDirectives): Boolean {
    if (enableAnvilAnnotations(directives) || ENABLE_HILT_INTEROP in directives) {
      return true
    }

    val daggerRequested = WITH_DAGGER in directives || ENABLE_DAGGER_INTEROP in directives
    return daggerRequested || enableDaggerKsp(directives)
  }

  fun enableDaggerKsp(directives: RegisteredDirectives): Boolean {
    // Hilt's processors need Dagger's KSP processor in the same round to generate the per-@Provides
    // factory classes that Metro's interop reads via `loadExternalBindingContainer`.
    return ENABLE_DAGGER_KSP in directives || ENABLE_HILT_KSP in directives
  }

  fun enableAnvilKsp(directives: RegisteredDirectives): Boolean {
    return ENABLE_ANVIL_KSP in directives
  }

  fun enableGuiceInterop(directives: RegisteredDirectives): Boolean {
    return GUICE_ANNOTATIONS in directives || ENABLE_GUICE_INTEROP in directives
  }

  fun includeMetroRuntimeCoroutines(directives: RegisteredDirectives): Boolean {
    val include = ENABLE_SUSPEND_PROVIDERS in directives || WITH_RUNTIME_COROUTINES in directives
    return include && WITHOUT_RUNTIME_COROUTINES !in directives
  }
}
