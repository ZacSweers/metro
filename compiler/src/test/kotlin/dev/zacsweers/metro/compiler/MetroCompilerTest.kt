// Copyright (C) 2021 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler

import com.google.common.truth.Truth.assertThat
import com.tschuchort.compiletesting.CompilationResult
import com.tschuchort.compiletesting.JvmCompilationResult
import com.tschuchort.compiletesting.KotlinCompilation
import com.tschuchort.compiletesting.PluginOption
import com.tschuchort.compiletesting.SourceFile
import com.tschuchort.compiletesting.SourceFile.Companion.java
import com.tschuchort.compiletesting.SourceFile.Companion.kotlin
import com.tschuchort.compiletesting.addPreviousResultToClasspath
import dev.zacsweers.metro.compiler.symbols.Symbols
import java.io.File
import java.nio.file.Path
import java.nio.file.Paths
import kotlin.io.path.absolutePathString
import okio.Buffer
import org.intellij.lang.annotations.Language
import org.jetbrains.kotlin.compiler.plugin.AbstractCliOption
import org.jetbrains.kotlin.compiler.plugin.CommandLineProcessor
import org.jetbrains.kotlin.compiler.plugin.CompilerPluginRegistrar
import org.jetbrains.kotlin.compiler.plugin.devkit.services.TEST_COMPILER_VERSION
import org.jetbrains.kotlin.config.CompilerConfiguration
import org.jetbrains.kotlin.name.ClassId
import org.junit.Rule
import org.junit.rules.TemporaryFolder

abstract class MetroCompilerTest {

  @Rule @JvmField val temporaryFolder: TemporaryFolder = TemporaryFolder()
  @Rule @JvmField val testInfo: TestInfoRule = TestInfoRule()

  // TODO every time we update this a ton of tests fail because their line numbers change
  //  would be nice to make this more flexible
  val defaultImports
    get() =
      listOf(
        "${Symbols.StringNames.METRO_RUNTIME_PACKAGE}.*",
        // For Callable access
        "java.util.concurrent.*",
      ) + extraImports

  protected open val extraImports: List<String>
    get() = emptyList()

  protected val kotlinVersion = TEST_COMPILER_VERSION
  private val testOmitRedundantMirrors =
    System.getProperty("metro.testOmitRedundantMirrors")?.toBooleanStrict()

  /**
   * Each access returns a fresh builder so compilations can configure their options independently.
   */
  protected val optionsBuilder: MetroOptions.Builder
    get() =
      MetroOptions.builder().apply {
        generateContributionHintsInFir = kotlinVersionSupportsTopLevelFirGen(kotlinVersion)
        omitRedundantMirrors =
          testOmitRedundantMirrors ?: kotlinVersionSupportsOmittingRedundantMirrors(kotlinVersion)
      }

  protected val debugOutputDir: Path
    get() =
      Paths.get(System.getProperty("metro.buildDir"))
        .resolve("metroDebug")
        .resolve(testInfo.currentClassName.substringAfterLast('.'))
        .resolve(testInfo.currentMethodName.replace(" ", "_"))

  private var compilationCount = 0

  private class MetroCompilerPluginRegistrarForTests : CompilerPluginRegistrar() {
    private val delegate = MetroCompilerPluginRegistrar()

    override fun ExtensionStorage.registerExtensions(configuration: CompilerConfiguration) =
      with(delegate) { registerExtensions(configuration) }

    override val pluginId: String = PLUGIN_ID
    override val supportsK2: Boolean = true
  }

  private class MetroCommandLineProcessorForTests : CommandLineProcessor {
    private val delegate = MetroCommandLineProcessor()

    override val pluginId: String = PLUGIN_ID

    override fun processOption(
      option: AbstractCliOption,
      value: String,
      configuration: CompilerConfiguration,
    ) = delegate.processOption(option, value, configuration)

    override val pluginOptions: Collection<AbstractCliOption>
      get() = delegate.pluginOptions
  }

  protected fun MetroOptions.Builder.prepareCompilation(
    vararg sourceFiles: SourceFile,
    debug: Boolean = MetroOption.DEBUG.raw.defaultValue.expectAs(),
    previousCompilationResult: JvmCompilationResult? = null,
    compilationName: String = "compilation${compilationCount++}",
  ): KotlinCompilation {
    return KotlinCompilation().apply {
      workingDir = temporaryFolder.newFolder(compilationName)
      compilerPluginRegistrars = listOf(MetroCompilerPluginRegistrarForTests())
      val processor = MetroCommandLineProcessorForTests()
      commandLineProcessors = listOf(processor)
      pluginOptions = toPluginOptions(processor, forceDebug = debug)
      val fixtureClasspath = System.getProperty("metro.compilerFixtureClasspath")
      classpaths = fixtureClasspath.split(File.pathSeparator).map(::File)
      kotlinStdLibJar = null
      kotlinStdLibJdkJar = null
      kotlinReflectJar = null
      kotlinScriptRuntimeJar = null
      sources = sourceFiles.asList()
      verbose = false
      jvmTarget = JVM_TARGET
      kotlincArguments += listOf("-jvm-default=no-compatibility", "-Xverify-ir=error")

      if (previousCompilationResult != null) {
        addPreviousResultToClasspath(previousCompilationResult)
      }
    }
  }

  // Pass the original inputs so the compiler applies the chunking factor only once.
  private fun MetroOptions.Builder.toPluginOptions(
    processor: CommandLineProcessor,
    forceDebug: Boolean,
  ): List<PluginOption> = buildList {
    for (entry in MetroOption.entries) {
      val name = entry.raw.name
      val value: Any? =
        when (entry) {
          DEBUG -> debug || forceDebug
          ENABLED -> enabled
          REPORTS_DESTINATION -> reportsDestination?.absolutePathString().orEmpty()
          TRACE_DESTINATION -> traceDestination?.absolutePathString().orEmpty()
          GENERATE_ASSISTED_FACTORIES -> generateAssistedFactories
          ENABLE_TOP_LEVEL_FUNCTION_INJECTION -> enableTopLevelFunctionInjection
          FUNCTION_INJECT_ANNOTATIONS_OVERRIDE ->
            functionInjectAnnotationsOverride?.joinToString(":")
          GENERATE_CONTRIBUTION_HINTS -> generateContributionHints
          GENERATE_CONTRIBUTION_HINTS_IN_FIR -> generateContributionHintsInFir
          GENERATE_CLASSES_IN_IR -> generateClassesInIr
          ENABLE_PRIVATE_PROVIDER_PROPERTIES -> enablePrivateProviderProperties
          SHRINK_UNUSED_BINDINGS -> shrinkUnusedBindings
          FUNCTION_CHUNKING_FACTOR -> functionChunkingFactor
          STATEMENTS_PER_INIT_FUN -> statementsPerInitFun
          ENABLE_GRAPH_SHARDING -> enableGraphSharding
          KEYS_PER_GRAPH_SHARD -> keysPerGraphShard
          MERGED_SUPERTYPE_CHUNK_SIZE -> mergedSupertypeChunkSize
          MULTIBINDING_CHUNK_SIZE -> multibindingChunkSize
          MULTIBINDING_GETTER_THRESHOLD -> multibindingGetterThreshold
          FORCE_PROVIDER_GETTERS -> forceProviderGetters
          PUBLIC_SCOPED_PROVIDER_SEVERITY -> publicScopedProviderSeverity
          NON_PUBLIC_CONTRIBUTION_SEVERITY -> nonPublicContributionSeverity
          WARN_ON_INJECT_ANNOTATION_PLACEMENT -> warnOnInjectAnnotationPlacement
          INTEROP_ANNOTATIONS_NAMED_ARG_SEVERITY -> interopAnnotationsNamedArgSeverity
          UNUSED_GRAPH_INPUTS_SEVERITY -> unusedGraphInputsSeverity
          DERIVED_BINDING_OVERLAP_SEVERITY -> derivedBindingOverlapSeverity
          ENABLE_SWITCHING_PROVIDERS -> enableSwitchingProviders
          LOGGING -> enabledLoggers.takeIf { it.isNotEmpty() }?.joinToString("|") { it.name }
          ENABLE_DAGGER_RUNTIME_INTEROP -> enableDaggerRuntimeInterop
          MAX_IR_ERRORS_COUNT -> maxIrErrorsCount
          CUSTOM_PROVIDER -> customProviderTypes.asClassIdOption()
          CUSTOM_LAZY -> customLazyTypes.asClassIdOption()
          CUSTOM_ASSISTED -> customAssistedAnnotations.asClassIdOption()
          CUSTOM_ASSISTED_FACTORY -> customAssistedFactoryAnnotations.asClassIdOption()
          CUSTOM_ASSISTED_INJECT -> customAssistedInjectAnnotations.asClassIdOption()
          CUSTOM_BINDS -> customBindsAnnotations.asClassIdOption()
          CUSTOM_CONTRIBUTES_TO -> customContributesToAnnotations.asClassIdOption()
          CUSTOM_CONTRIBUTES_BINDING -> customContributesBindingAnnotations.asClassIdOption()
          CUSTOM_ELEMENTS_INTO_SET -> customElementsIntoSetAnnotations.asClassIdOption()
          CUSTOM_DEPENDENCY_GRAPH -> customGraphAnnotations.asClassIdOption()
          CUSTOM_DEPENDENCY_GRAPH_FACTORY -> customGraphFactoryAnnotations.asClassIdOption()
          CUSTOM_INJECT -> customInjectAnnotations.asClassIdOption()
          CUSTOM_INTO_MAP -> customIntoMapAnnotations.asClassIdOption()
          CUSTOM_INTO_SET -> customIntoSetAnnotations.asClassIdOption()
          CUSTOM_MAP_KEY -> customMapKeyAnnotations.asClassIdOption()
          CUSTOM_MULTIBINDS -> customMultibindsAnnotations.asClassIdOption()
          CUSTOM_PROVIDES -> customProvidesAnnotations.asClassIdOption()
          CUSTOM_QUALIFIER -> customQualifierAnnotations.asClassIdOption()
          CUSTOM_SCOPE -> customScopeAnnotations.asClassIdOption()
          CUSTOM_BINDING_CONTAINER -> customBindingContainerAnnotations.asClassIdOption()
          CUSTOM_CONTRIBUTES_INTO_SET -> customContributesIntoSetAnnotations.asClassIdOption()
          CUSTOM_GRAPH_EXTENSION -> customGraphExtensionAnnotations.asClassIdOption()
          CUSTOM_GRAPH_EXTENSION_FACTORY -> customGraphExtensionFactoryAnnotations.asClassIdOption()
          CUSTOM_ORIGIN -> customOriginAnnotations.asClassIdOption()
          CUSTOM_OPTIONAL_BINDING -> customOptionalBindingAnnotations.asClassIdOption()
          ENABLE_DAGGER_ANVIL_INTEROP -> enableDaggerAnvilInterop
          ENABLE_FULL_BINDING_GRAPH_VALIDATION -> enableFullBindingGraphValidation
          ENABLE_GRAPH_IMPL_CLASS_AS_RETURN_TYPE -> enableGraphImplClassAsReturnType
          OPTIONAL_BINDING_BEHAVIOR -> optionalBindingBehavior
          CONTRIBUTES_AS_INJECT -> contributesAsInject
          ENABLE_KLIB_PARAMS_CHECK -> enableKlibParamsCheck
          PATCH_KLIB_PARAMS -> patchKlibParams
          INTEROP_INCLUDE_JAVAX_ANNOTATIONS,
          INTEROP_INCLUDE_JAKARTA_ANNOTATIONS,
          INTEROP_INCLUDE_DAGGER_ANNOTATIONS,
          INTEROP_INCLUDE_KOTLIN_INJECT_ANNOTATIONS,
          INTEROP_INCLUDE_ANVIL_ANNOTATIONS,
          INTEROP_INCLUDE_KOTLIN_INJECT_ANVIL_ANNOTATIONS,
          INTEROP_INCLUDE_GUICE_ANNOTATIONS -> false
          ENABLE_GUICE_RUNTIME_INTEROP -> enableGuiceRuntimeInterop
          FORCE_ENABLE_FIR_IN_IDE -> forceEnableFirInIde
          PLUGIN_ORDER_SET -> pluginOrderSet?.toString().orEmpty()
          COMPILER_VERSION -> compilerVersion.orEmpty()
          COMPILER_VERSION_ALIASES ->
            compilerVersionAliases.entries.joinToString(":") { (alias, version) ->
              "$alias=$version"
            }
          PARALLEL_THREADS -> parallelThreads
          BUFFERED_IC_TRACKING -> bufferedIcTracking
          OMIT_REDUNDANT_MIRRORS -> testOmitRedundantMirrors ?: omitRedundantMirrors
          FIX_EMPTY_SMAP_RANGES -> fixEmptySmapRanges
          ENABLE_PROVIDER_INLINING -> enableProviderInlining
          ENABLE_FUNCTION_PROVIDERS -> enableFunctionProviders
          ENABLE_SUSPEND_PROVIDERS -> enableSuspendProviders
          ENABLE_DERIVED_BINDINGS -> enableDerivedBindings
          DESUGARED_PROVIDER_SEVERITY -> desugaredProviderSeverity
          ENABLE_KCLASS_TO_CLASS_INTEROP -> enableKClassToClassInterop
          GENERATE_CONTRIBUTION_PROVIDERS -> generateContributionProviders
          ENABLE_CIRCUIT_CODEGEN -> enableCircuitCodegen
          INTEROP_INCLUDE_HILT_ANNOTATIONS -> enableHiltInterop
          DIAGNOSTICS_RENDER_MODE -> diagnosticsRenderMode
          ENABLE_RUNTIME_TRACING -> enableRuntimeTracing
          GENERATE_STATIC_ANNOTATIONS -> generateStaticAnnotations
          COMPANION_MODE -> companionMode
          MEMBER_NAMING_STRATEGY -> memberNamingStrategy
          MAX_GENERATED_CLASS_NAME_LENGTH -> maxGeneratedClassNameLength
          DIAGNOSTIC_LEVEL -> {
            for ((diagnostic, severity) in diagnosticLevels) {
              add(PluginOption(processor.pluginId, name, "$diagnostic:${severity.levelName}"))
            }

            continue
          }
        }

      if (value != null) {
        add(PluginOption(processor.pluginId, name, value.toString()))
      }
    }
  }

  private fun Set<ClassId>.asClassIdOption(): String? {
    if (isEmpty()) {
      return null
    }

    return joinToString(":")
  }

  /**
   * Returns a [SourceFile] representation of this [source]. This includes common imports from
   * Metro.
   */
  protected fun source(
    @Language("kotlin") source: String,
    fileNameWithoutExtension: String? = null,
    packageName: String = "test",
    vararg extraImports: String,
  ): SourceFile {
    val fileName =
      fileNameWithoutExtension
        ?: CLASS_NAME_REGEX.find(source)?.groups?.get("name")?.value
        ?: FUNCTION_NAME_REGEX.find(source)?.groups?.get("name")?.value?.capitalizeUS()
        ?: "source"
    return kotlin(
      "${fileName}.kt",
      buildString {
        // Package statement
        appendLine("package $packageName")

        // Imports
        for (import in (defaultImports + extraImports)) {
          appendLine("import $import")
        }

        appendLine()
        appendLine()
        appendLine(source)
      },
    )
  }

  /**
   * Returns a [SourceFile] representation of this [source]. This includes common imports from
   * Metro.
   */
  protected fun sourceJava(
    @Language("java") source: String,
    fileNameWithoutExtension: String? = null,
    packageName: String = "test",
    vararg extraImports: String,
  ): SourceFile {
    val fileName =
      fileNameWithoutExtension
        ?: CLASS_NAME_REGEX.find(source)?.groups?.get("name")?.value
        ?: FUNCTION_NAME_REGEX.find(source)?.groups?.get("name")?.value?.capitalizeUS()
        ?: "source"
    return java(
      "${fileName}.java",
      buildString {
        // Package statement
        appendLine("package $packageName;")

        // Imports
        for (import in (defaultImports + extraImports)) {
          appendLine("import $import;")
        }

        appendLine()
        appendLine()
        appendLine(source)
      },
    )
  }

  @IgnorableReturnValue
  protected fun compile(
    vararg sourceFiles: SourceFile,
    optionsBuilder: MetroOptions.Builder = this.optionsBuilder,
    debug: Boolean = MetroOption.DEBUG.raw.defaultValue.expectAs(),
    expectedExitCode: KotlinCompilation.ExitCode = KotlinCompilation.ExitCode.OK,
    compilationBlock: KotlinCompilation.() -> Unit = {},
    previousCompilationResult: JvmCompilationResult? = null,
    compilationName: String = "compilation${compilationCount++}",
    body: JvmCompilationResult.() -> Unit = {},
  ): JvmCompilationResult {
    val cleaningOutput = Buffer()
    val compilation =
      optionsBuilder
        .prepareCompilation(
          sourceFiles = sourceFiles,
          debug = debug,
          previousCompilationResult = previousCompilationResult,
          compilationName = compilationName,
        )
        .apply(compilationBlock)
        .apply { this.messageOutputStream = cleaningOutput.outputStream() }

    val result = compilation.compile()

    // Print cleaned output
    while (!cleaningOutput.exhausted()) {
      println(cleaningOutput.readUtf8Line()?.cleanOutputLine())
    }

    // Print generated files if debug is enabled
    if (debug) {
      compilation.workingDir
        .walkTopDown()
        .filter { file -> file.extension.let { it == "kt" || it == "java" } }
        .filterNot {
          // Don't print test sources
          it.absolutePath.contains("sources")
        }
        .forEach { file ->
          println("Generated source file: ${file.name}")
          println(file.readText())
          println()
        }

      val targetDir = debugOutputDir.resolve(compilationName).toFile()
      compilation.workingDir.copyRecursively(targetDir, overwrite = true)
    }

    return result
      .apply {
        if (exitCode != expectedExitCode) {
          throw AssertionError(
            "Compilation exited with $exitCode but expected ${expectedExitCode}:\n${messages}",
          )
        }
      }
      .apply(body)
  }

  protected fun CompilationResult.assertContains(message: String) {
    assertThat(messages).contains(message)
  }

  companion object {
    val CLASS_NAME_REGEX = Regex("(class|object|interface) (?<name>[a-zA-Z0-9_]+)")
    val FUNCTION_NAME_REGEX = Regex("fun( <[a-zA-Z0-9_]+>)? (?<name>[a-zA-Z0-9_]+)")

    val COMPOSE_ANNOTATIONS =
      kotlin(
        "Composable.kt",
        """
    package androidx.compose.runtime

    @Target(
      AnnotationTarget.FUNCTION,
      AnnotationTarget.TYPE,
      AnnotationTarget.TYPE_PARAMETER,
      AnnotationTarget.PROPERTY_GETTER
    )
    annotation class Composable

    @MustBeDocumented
    @Target(
        AnnotationTarget.CLASS,
        AnnotationTarget.FUNCTION,
        AnnotationTarget.PROPERTY_GETTER,
        AnnotationTarget.PROPERTY
    )
    @Retention(AnnotationRetention.BINARY)
    @StableMarker
    annotation class Stable

    @MustBeDocumented
    @Target(AnnotationTarget.ANNOTATION_CLASS, AnnotationTarget.CLASS)
    @Retention(AnnotationRetention.BINARY)
    annotation class StableMarker
    """,
      )
  }
}
