// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler

import com.google.common.truth.Truth.assertThat
import com.tschuchort.compiletesting.KotlinCompilation.ExitCode
import com.tschuchort.compiletesting.SourceFile
import dev.zacsweers.metro.compiler.compat.KotlinToolingVersion
import java.net.URLClassLoader
import org.intellij.lang.annotations.Language
import org.jetbrains.kotlin.compiler.plugin.CompilerPluginRegistrar
import org.jetbrains.kotlin.config.CompilerConfiguration
import org.jetbrains.kotlin.config.JVMConfigurationKeys
import org.jetbrains.kotlin.config.LanguageVersionSettingsImpl
import org.jetbrains.kotlin.config.languageVersionSettings
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test

class HeaderModeTest : MetroCompilerTest() {
  @Before
  fun requireHeaders() {
    assumeTrue(kotlinVersion >= KotlinToolingVersion("2.3.20"))
  }

  @Test
  fun skipBodiesAloneDefersGraphValidationInMetro() {
    val file =
      source(
        """
        interface Service
        @DependencyGraph interface AppGraph {
          val service: Service
        }
        """
          .trimIndent(),
      )
    compile(
      file,
      compilationBlock = {
        // Kotlin's JVM backend needs a stub writer for methods without bodies.
        kotlincArguments += "-Xheader-mode"
        compilerPluginRegistrars = listOf(SkipBodiesRegistrar)
      },
    ) {
      assertThat(messages).doesNotContain("[Metro/MissingBinding]")
      assertThat(messages).doesNotContain("FIR-only")
    }

    compile(file, expectedExitCode = ExitCode.COMPILATION_ERROR) {
      assertContains("[Metro/MissingBinding]")
    }
  }

  @Test
  fun consumerUsesDefaultArgumentOnInjectedFunction() {
    checkHeader(
      """
      @Inject fun Message(prefix: String, @Assisted suffix: Char = 'K'): String = prefix + suffix
      """,
      """
      @DependencyGraph interface AppGraph {
        val message: Message
        @Provides fun prefix(): String = "O"
      }
      fun box(): String = createGraph<AppGraph>().message()
      """,
      optionsBuilder.apply { enableTopLevelFunctionInjection = true },
    )
  }

  @Test
  fun consumerUsesGeneratedContributionProvidersFromHeader() {
    checkHeader(
      """
      interface Prefix {
        val value: String
      }
      @ContributesBinding(AppScope::class)
      @Inject internal class DefaultPrefix(override val value: String = "O") : Prefix

      interface MessageFactory {
        fun create(suffix: String): Message
      }
      @AssistedInject class Message(prefix: Prefix, @Assisted suffix: String) {
        val value: String = prefix.value + suffix

        @ContributesBinding(AppScope::class)
        @AssistedFactory interface Factory : MessageFactory {
          override fun create(suffix: String): Message
        }
      }
      """,
      """
      @DependencyGraph(AppScope::class) interface AppGraph {
        val factory: MessageFactory
      }
      fun box(): String = createGraph<AppGraph>().factory.create("K").value
      """,
      optionsBuilder.apply { generateContributionProviders = true },
    )
  }

  @Test
  fun consumerReadsProviderFieldFromFullLibrary() {
    checkHeader(
      """
      @BindingContainer object Messages {
        @Provides @JvmField val message: String = listOf("O", "K").joinToString("")
      }
      """,
      """
      @DependencyGraph(bindingContainers = [Messages::class])
      interface AppGraph {
        val message: String
      }
      fun box(): String = createGraph<AppGraph>().message
      """,
      optionsBuilder.apply { enableProviderInlining = true },
    )
  }

  @Test
  fun consumerResolvesAssistedFactoryFromHeader() {
    checkHeader(
      """
      @Inject class Prefix {
        val value: String = "O"
      }
      @AssistedInject class Message(prefix: Prefix, @Assisted suffix: String) {
        val value: String = prefix.value + suffix

        @AssistedFactory interface Factory {
          fun create(suffix: String): Message
        }
      }
      """,
      """
      @DependencyGraph interface AppGraph {
        val factory: Message.Factory
      }
      fun box(): String = createGraph<AppGraph>().factory.create("K").value
      """,
    )
  }

  @Test
  fun missingInheritedInjectorMetadataIsReportedInHeaders() {
    val upstream =
      compile(
        source(
          """
          @HasMemberInjections open class Base {
            @Inject lateinit var inherited: String
          }
          """
            .trimIndent(),
        ),
        optionsBuilder = optionsBuilder.enabled(false),
      )

    compile(
      source(
        """
        class Child : Base() {
          @Inject lateinit var own: String
        }
        """
          .trimIndent(),
      ),
      previousCompilationResult = upstream,
      compilationBlock = { kotlincArguments += "-Xheader-mode" },
      expectedExitCode = ExitCode.COMPILATION_ERROR,
    ) {
      assertContains("[Metro/UnprocessedUpstreamDeclaration]")
    }
  }

  @Test
  fun consumerInjectsMembersFromHeader() {
    checkHeader(
      """
      @HasMemberInjections class Target {
        @Inject lateinit var message: String
      }
      """,
      """
      @DependencyGraph interface AppGraph {
        @Provides fun message(): String = "OK"
        fun inject(target: Target)
      }
      fun box(): String {
        val target = Target()
        createGraph<AppGraph>().inject(target)
        return target.message
      }
      """,
    )
  }

  @Test
  fun missingBindingIsReportedOnlyDuringFullCompilation() {
    checkGraphDiagnostic(
      """
      interface Service
      @DependencyGraph interface AppGraph {
        val service: Service
      }
      """,
      "MissingBinding",
    )
  }

  @Test
  fun dependencyCycleIsReportedOnlyDuringFullCompilation() {
    checkGraphDiagnostic(
      """
      @Inject class First(val second: Second)
      @Inject class Second(val first: First)
      @DependencyGraph interface AppGraph {
        val first: First
      }
      """,
      "DependencyCycle",
    )
  }

  @Test
  fun consumerResolvesInjectedClassFromHeader() {
    checkHeader(
      """
      @Inject class Service {
        fun value(): String = "OK"
      }
      """,
      """
      @DependencyGraph interface AppGraph {
        val service: Service
      }
      fun box(): String = createGraph<AppGraph>().service.value()
      """,
    )
  }

  @Test
  fun consumerCreatesGraphFromHeader() {
    checkGraphFactory(optionsBuilder)
  }

  @Test
  fun consumerUsesIrGeneratedGraphFactoryWithoutCompanion() {
    assumeTrue(kotlinVersion >= KotlinToolingVersion("2.4.20-dev-6138"))
    checkGraphFactory(
      optionsBuilder.apply {
        generateClassesInIr = true
        companionMode = CompanionMode.NONE
      },
    )
  }

  @Test
  fun consumerCallsStaticGraphCreatorWithDefaultArgument() {
    assumeTrue(kotlinVersion >= KotlinToolingVersion("2.5.0-dev-7307"))
    checkHeader(
      """
      @DependencyGraph interface LibraryGraph {
        val value: String
        @DependencyGraph.Factory interface Factory {
          fun build(@Provides value: String = "OK"): LibraryGraph
        }
      }
      """,
      """
      fun box(): String = LibraryGraph.build().value
      """,
      optionsBuilder.apply {
        generateClassesInIr = true
        companionMode = CompanionMode.COMPANION_BLOCK
      },
    )
  }

  @Test
  fun consumerIncludesMultibindingAccessorFromHeader() {
    checkHeader(
      """
      @DependencyGraph interface LibraryGraph {
        val messages: Set<String>
        @Provides @IntoSet fun message(): String = "OK"
      }
      """,
      """
      @DependencyGraph interface AppGraph {
        val messages: Set<String>
        @DependencyGraph.Factory interface Factory {
          fun create(@Includes library: LibraryGraph): AppGraph
        }
      }
      fun box(): String = createGraphFactory<AppGraph.Factory>()
        .create(createGraph<LibraryGraph>()).messages.single()
      """,
    )
  }

  @Test
  fun consumerDiscoversContributedProviderAndAccessor() {
    checkHeader(
      """
      abstract class Scope
      @ContributesTo(Scope::class) interface Contribution {
        val message: String
      }
      @BindingContainer @ContributesTo(Scope::class) object Messages {
        @Provides fun message(): String = "OK"
      }
      """,
      """
      @DependencyGraph(Scope::class) interface AppGraph
      fun box(): String = createGraph<AppGraph>().message
      """,
    )
  }

  @Test
  fun consumerDiscoversContributedGraphExtensionFactory() {
    checkHeader(
      """
      abstract class ParentScope
      @GraphExtension interface ChildGraph {
        val message: String
        @GraphExtension.Factory @ContributesTo(ParentScope::class)
        interface Factory {
          fun child(): ChildGraph
        }
      }
      """,
      """
      @DependencyGraph(ParentScope::class) interface AppGraph {
        @Provides fun message(): String = "OK"
      }
      fun box(): String = createGraph<AppGraph>().child().message
      """,
    )
  }

  @Test
  fun consumerInlinesReifiedProviderHelper() {
    assumeTrue(kotlinVersion >= KotlinToolingVersion("2.5.0-Beta1"))
    checkHeader(
      """
      class Label<T>(val value: String)
      class OK
      @BindingContainer object Labels {
        @PublishedApi @Provides
        internal inline fun <reified T> label(): Label<T> = Label(T::class.simpleName!!)
      }
      """,
      """
      @DependencyGraph(bindingContainers = [Labels::class])
      interface AppGraph {
        val label: Label<OK>
      }
      fun box(): String = createGraph<AppGraph>().label.value
      """,
      optionsBuilder.apply { enableDerivedBindings = true },
      headerFlags = listOf("-Xheader-mode-type=compilation"),
    )
  }

  @Test
  fun consumerUsesCopiedConstructorDefault() {
    checkHeader(
      """
      @DependencyGraph interface Source {
        val value: String
        @Provides fun value(): String = "OK"
      }
      @Inject class Client(val read: () -> String = { createGraph<Source>().value })
      """,
      """
      @DependencyGraph interface AppGraph {
        val client: Client
      }
      fun box(): String = createGraph<AppGraph>().client.read()
      """,
    )
  }

  @Test
  fun graphHeaderRetainsInheritedScope() {
    val file =
      source(
        """
        @SingleIn(AppScope::class) interface Parent
        @DependencyGraph interface AppGraph : Parent
        """
          .trimIndent(),
      )
    val header = compile(file, compilationBlock = { kotlincArguments += "-Xheader-mode" })
    val full = compile(file)
    for (result in listOf(full, header)) {
      val graph = result.classLoader.loadClass("test.AppGraph")
      assertThat(graph.declaredAnnotations.map { it.annotationClass.simpleName })
        .contains("SingleIn")
    }
  }

  @Test
  fun inlineDynamicFactoryUsesSameNameAcrossSourceRoots() {
    assumeTrue(kotlinVersion >= KotlinToolingVersion("2.5.0-Beta1"))
    checkHeader(
      """
      @BindingContainer object Messages {
        @Provides fun message(): String = "OK"
      }
      @DependencyGraph interface Source {
        val message: String
        @Provides fun message(): String = "default"
        @DependencyGraph.Factory interface Factory {
          fun create(): Source
        }
      }
      inline fun read(block: (Source) -> String): String =
        block(createDynamicGraphFactory<Source.Factory>(Messages).create())
      """,
      """
      fun box(): String = read { it.message }
      """,
    )
  }

  @Test
  fun inlineDynamicGraphIgnoresNonInlineSetter() {
    assumeTrue(kotlinVersion >= KotlinToolingVersion("2.5.0-Beta1"))
    checkHeader(
      """
      @BindingContainer object First
      @BindingContainer object Second
      @DependencyGraph interface AppGraph
      object Other {
        var graph: AppGraph?
          inline get() = null
          set(value) {
            createDynamicGraph<AppGraph>(First, Second)
          }
      }
      inline fun read(block: (AppGraph) -> String): String =
        block(createDynamicGraph<AppGraph>(Second, First))
      """,
      """
      fun box(): String = read { "OK" }
      """,
      headerFlags = listOf("-Xheader-mode-type=any"),
    )
  }

  @Test
  fun inlineDynamicGraphUsesSameConstructorAsFullLibrary() {
    assumeTrue(kotlinVersion >= KotlinToolingVersion("2.5.0-Beta1"))
    checkHeader(
      """
      @BindingContainer class Text(private val value: String) {
        @Provides fun text(): String = value
      }
      @BindingContainer class Number(private val value: Int) {
        @Provides fun number(): Int = value
      }
      @DependencyGraph interface Source {
        val text: String
        val number: Int
        @Provides fun text(): String = "default"
        @Provides fun number(): Int = 0
      }
      class Other {
        fun unused(): Source = createDynamicGraph<Source>(Text("wrong"), Number(1))
      }
      object Library {
        inline fun read(block: (Source) -> String): String =
          block(createDynamicGraph<Source>(Number(2), Text("OK")))
      }
      """,
      """
      fun box(): String = Library.read {
        check(it.number == 2)
        it.text
      }
      """,
      headerFlags = listOf("-Xheader-mode-type=any"),
    )
  }

  @Test
  fun inlineDynamicFactorySurvivesNewCallerInSameFile() {
    checkEarlierInlineFactory(
      """
      inline fun other(block: (AppGraph) -> String): String =
        block(createDynamicGraphFactory<AppGraph.Factory>(First, Second).create())
      """,
    )
  }

  @Test
  fun inlineDynamicFactorySurvivesNewMemberCaller() {
    checkEarlierInlineFactory(
      """
      object Other {
        inline fun other(block: (AppGraph) -> String): String =
          block(createDynamicGraphFactory<AppGraph.Factory>(First, Second).create())
      }
      """,
    )
  }

  @Test
  fun inlineDynamicMemberSurvivesCollidingContainerNames() {
    assumeTrue(kotlinVersion >= KotlinToolingVersion("2.5.0-Beta1"))
    val original =
      """
      inline fun read(block: (AppGraph) -> String): String =
        block(createDynamicGraph<AppGraph>(BB))
      """
    val added =
      """
      inline fun other(block: (AppGraph) -> String): String =
        block(createDynamicGraph<AppGraph>(Aa))
      """

    checkHeader(
      """
      @BindingContainer object Aa
      @BindingContainer object BB
      @DependencyGraph interface AppGraph
      """,
      """
      fun box(): String = Library.read { "OK" }
      """,
      headerFlags = listOf("-Xheader-mode-type=any"),
      headerFiles = listOf(source("object Library { $original }", "Calls")),
      fullFiles = listOf(source("object Library { $added $original }", "Calls")),
    )
  }

  @Test
  fun inlineDynamicGraphsSurviveReversedFileOrder() {
    assumeTrue(kotlinVersion >= KotlinToolingVersion("2.5.0-Beta1"))

    fun aa(dir: String) =
      sourceAt(
        "$dir/Aa.kt",
        """
        package test
        import dev.zacsweers.metro.*
        inline fun aa(block: (AppGraph) -> String): String =
          block(createDynamicGraph<AppGraph>(First, Second))
        """,
      )

    fun bb(dir: String) =
      sourceAt(
        "$dir/BB.kt",
        """
        package test
        import dev.zacsweers.metro.*
        inline fun bb(block: (AppGraph) -> String): String =
          block(createDynamicGraph<AppGraph>(Second, First))
        """,
      )

    checkHeader(
      """
      @BindingContainer object First
      @BindingContainer object Second
      @DependencyGraph interface AppGraph
      """,
      """
      fun box(): String = aa { a ->
        bb { b ->
          check(a::class != b::class)
          "OK"
        }
      }
      """,
      headerFlags = listOf("-Xheader-mode-type=any"),
      // Reverse the paths too. The compiler can sort its inputs.
      headerFiles = listOf(aa("0"), bb("1")),
      fullFiles = listOf(bb("0"), aa("1")),
    )
  }

  /** Inline the original constructor in a consumer before adding a second library call. */
  private fun checkEarlierInlineFactory(@Language("kotlin") added: String) {
    assumeTrue(kotlinVersion >= KotlinToolingVersion("2.5.0-Beta1"))
    val original =
      """
      inline fun read(block: (AppGraph) -> String): String =
        block(
          createDynamicGraphFactory<AppGraph.Factory>(
            Second.also { calls += "second" },
            First.also { calls += "first" },
          ).create()
        )
      """

    checkHeader(
      """
      val calls = mutableListOf<String>()
      @BindingContainer object First
      @BindingContainer object Second
      @DependencyGraph interface AppGraph {
        @DependencyGraph.Factory interface Factory {
          fun create(): AppGraph
        }
      }
      """,
      """
      fun box(): String = read {
        check(calls == listOf("second", "first"))
        "OK"
      }
      """,
      headerFlags = listOf("-Xheader-mode-type=any"),
      headerFiles = listOf(source(original, "Calls")),
      fullFiles = listOf(source(added + original, "Calls")),
    )
  }

  private fun checkGraphFactory(options: MetroOptions.Builder) {
    checkHeader(
      """
      @DependencyGraph interface LibraryGraph {
        val value: String
        @DependencyGraph.Factory interface Factory {
          fun create(@Provides value: String): LibraryGraph
        }
      }
      """,
      """
      fun box(): String = createGraphFactory<LibraryGraph.Factory>().create("OK").value
      """,
      options,
    )
  }

  private fun checkGraphDiagnostic(@Language("kotlin") graph: String, diagnostic: String) {
    val file = source(graph.trimIndent())
    compile(file, compilationBlock = { kotlincArguments += "-Xheader-mode" }) {
      assertThat(messages).doesNotContain("[Metro/$diagnostic]")
    }

    compile(file, expectedExitCode = ExitCode.COMPILATION_ERROR) {
      assertContains("[Metro/$diagnostic]")
    }
  }

  private fun checkHeader(
    @Language("kotlin") library: String,
    @Language("kotlin") consumer: String,
    options: MetroOptions.Builder = optionsBuilder,
    headerFlags: List<String> = emptyList(),
    headerFiles: List<SourceFile> = emptyList(),
    fullFiles: List<SourceFile> = emptyList(),
  ) {
    val file = source(library.trimIndent(), "Library")
    val compilerFlags =
      if (options.companionMode.requiresCompanionBlocks) {
        listOf("-Xcompanion-blocks")
      } else {
        emptyList()
      }
    val header =
      compile(
        file,
        *headerFiles.toTypedArray(),
        optionsBuilder = options,
        compilationBlock = {
          kotlincArguments += compilerFlags
          kotlincArguments += "-Xheader-mode"
          kotlincArguments += headerFlags
        },
      )
    val app =
      compile(
        source(consumer.trimIndent(), "Consumer"),
        optionsBuilder = options,
        compilationBlock = { kotlincArguments += compilerFlags },
        previousCompilationResult = header,
      )
    val full =
      compile(
        file,
        *fullFiles.toTypedArray(),
        optionsBuilder = options,
        compilationBlock = { kotlincArguments += compilerFlags },
      )

    // The consumer's compiler class loader includes the header. Only load the full library at
    // runtime.
    URLClassLoader(arrayOf(app.outputDirectory.toURI().toURL()), full.classLoader).use { loader ->
      val result = loader.loadClass("test.ConsumerKt").getMethod("box").invoke(null)
      assertThat(result).isEqualTo("OK")
    }
  }

  private object SkipBodiesRegistrar : CompilerPluginRegistrar() {
    override val pluginId = "test.skip-bodies"
    override val supportsK2 = true

    override fun ExtensionStorage.registerExtensions(configuration: CompilerConfiguration) {
      // Give Metro only the JVM configuration key. The backend keeps its header setting.
      val stubs = configuration.copy()
      stubs.languageVersionSettings = LanguageVersionSettingsImpl.DEFAULT
      stubs.put(JVMConfigurationKeys.SKIP_BODIES, true)
      with(MetroCompilerPluginRegistrar()) { registerExtensions(stubs) }
    }
  }
}
