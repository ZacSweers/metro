// Copyright (C) 2025 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
@file:Suppress("FunctionName")

package dev.zacsweers.metro.gradle

import com.autonomousapps.kit.GradleBuilder.build
import com.autonomousapps.kit.GradleBuilder.buildAndFail
import com.autonomousapps.kit.GradleProject
import com.autonomousapps.kit.GradleProject.DslKind
import com.autonomousapps.kit.gradle.Plugin
import com.google.common.truth.Truth.assertThat
import dev.zacsweers.metro.compiler.DEFAULT_MAX_GENERATED_CLASS_NAME_LENGTH
import dev.zacsweers.metro.compiler.MIN_GENERATED_CLASS_NAME_LENGTH
import dev.zacsweers.metro.compiler.graph.explanation.BindingExplanation
import dev.zacsweers.metro.compiler.graph.explanation.BindingReason
import dev.zacsweers.metro.gradle.analysis.AggregatedGraphMetadata
import dev.zacsweers.metro.gradle.analysis.FullAnalysisReport
import java.io.File
import kotlin.io.path.Path
import kotlin.io.path.exists
import kotlin.io.path.name
import kotlin.io.path.readText
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import org.gradle.testkit.runner.TaskOutcome
import org.junit.Assume.assumeTrue
import org.junit.Test

class MetroArtifactsTest {
  @OptIn(ExperimentalSerializationApi::class)
  private val reportJson = Json {
    ignoreUnknownKeys = true
    prettyPrint = true
    prettyPrintIndent = "  "
  }

  /**
   * Keeps the existing report snapshots focused while the tests check explanations separately. It
   * also drops each graph's `sourceFile` because it's an absolute path on the test machine.
   */
  private fun withoutBindingExplanations(content: String): String {
    val report = reportJson.parseToJsonElement(content).jsonObject
    val graphs =
      report.getValue("graphs").jsonArray.map { graph ->
        JsonObject(graph.jsonObject - "bindingExplanations" - "sourceFile")
      }
    return reportJson.encodeToString(
      JsonObject.serializer(),
      JsonObject(report + ("graphs" to JsonArray(graphs))),
    )
  }

  /** Reads the shared explanation schema from each graph in an exported report. */
  private fun bindingExplanations(content: String): List<List<BindingExplanation>> =
    reportJson.parseToJsonElement(content).jsonObject.getValue("graphs").jsonArray.map { graph ->
      reportJson.decodeFromJsonElement(graph.jsonObject.getValue("bindingExplanations"))
    }

  @Test
  fun `metroEnv task creates human-readable output`() {
    val fixture =
      object : MetroProject(multiplatform = false) {
        override fun sources() =
          listOf(
            source(
              """
              @DependencyGraph
              interface AppGraph
              """,
              "AppGraph",
            ),
          )
      }

    val project = fixture.gradleProject

    build(project.rootDir, "metroEnv")

    val report =
      project.rootDir
        .toPath()
        .resolve("build/reports/metro/env")
        .toFile()
        .walk()
        .single { it.name == "main.txt" }
        .toPath()
    assertTrue(report.exists(), "Metro environment report should exist")

    val content = report.readText()
    assertThat(content).contains("Metro environment report")
    assertThat(content).contains("Project")
    assertThat(content).contains("Versions")
    assertThat(content).contains("Kotlin compiler options")
    assertThat(content).contains("Metro compiler plugin options")
    assertThat(content).contains("  compilation: main")
    assertThat(content).contains("    enabled = true")
    assertThat(content).contains("    reports-destination = ")
  }

  @Test
  fun `raw generated class name limit below the minimum reports a compiler error`() {
    val testJavaHome = File(System.getProperty("java.home")).invariantSeparatorsPath
    val invalidLimit = MIN_GENERATED_CLASS_NAME_LENGTH - 1
    val fixture =
      object :
        MetroProject(
          multiplatform = false,
          additionalGradleProperties = listOf("org.gradle.java.home=$testJavaHome"),
        ) {
        override fun StringBuilder.onBuildScript() {
          appendLine(
            """
            metro {
              compilerOptions { put("max-generated-class-name-length", "$invalidLimit") }
            }
            """
              .trimIndent(),
          )
        }

        override fun sources() =
          listOf(
            source(
              """
              @DependencyGraph
              interface AppGraph
              """,
              "AppGraph",
            ),
          )
      }

    val result = buildAndFail(fixture.gradleProject.rootDir, "compileKotlin")
    assertThat(result.output)
      .contains(
        "max-generated-class-name-length must be at least " +
          "$MIN_GENERATED_CLASS_NAME_LENGTH but was $invalidLimit",
      )
  }

  @Test
  fun `Gradle omits FIR hint option by default when generateClassesInIr is overridden`() {
    val compilerVersion = getTestCompilerToolingVersion()
    val generateClassesInIr = compilerVersion < KotlinToolingVersion("2.4.20-dev-6138")
    val fixture =
      object :
        MetroProject(
          multiplatform = false,
          additionalGradleProperties = listOf("metro.generateClassesInIr=$generateClassesInIr"),
        ) {
        override fun sources() =
          listOf(
            source(
              """
              @DependencyGraph
              interface AppGraph
              """,
              "AppGraph",
            ),
          )
      }

    val project = fixture.gradleProject

    build(project.rootDir, "metroEnv")

    val content =
      project.rootDir
        .toPath()
        .resolve("build/reports/metro/env")
        .toFile()
        .walk()
        .single { it.name == "main.txt" }
        .readText()
    assertThat(content).contains("    generate-classes-in-ir = $generateClassesInIr")
    assertThat(content).doesNotContain("    generate-contribution-hints-in-fir =")
  }

  @Test
  fun `Gradle emits explicit FIR hint option`() {
    val fixture =
      object : MetroProject(multiplatform = false) {
        override fun StringBuilder.onBuildScript() {
          appendLine(
            """
            @OptIn(
              dev.zacsweers.metro.gradle.DelicateMetroGradleApi::class,
              dev.zacsweers.metro.gradle.ExperimentalMetroGradleApi::class,
            )
            metro {
              generateContributionHintsInFir.set(false)
            }
            """
              .trimIndent(),
          )
        }

        override fun sources() =
          listOf(
            source(
              """
              @DependencyGraph
              interface AppGraph
              """,
              "AppGraph",
            ),
          )
      }

    val project = fixture.gradleProject

    build(project.rootDir, "metroEnv")

    val content =
      project.rootDir
        .toPath()
        .resolve("build/reports/metro/env")
        .toFile()
        .walk()
        .single { it.name == "main.txt" }
        .readText()
    assertThat(content).contains("    generate-contribution-hints-in-fir = false")
  }

  @Test
  fun `diagnosticsRenderMode resolves AUTO plugin-side and explicit values pass through`() {
    val fixture =
      object : MetroProject(multiplatform = false) {
        override fun sources() =
          listOf(
            source(
              """
              @DependencyGraph
              interface AppGraph
              """,
              "AppGraph",
            ),
          )
      }

    val project = fixture.gradleProject

    fun envReport(): String =
      project.rootDir
        .toPath()
        .resolve("build/reports/metro/env")
        .toFile()
        .walk()
        .single { it.name == "main.txt" }
        .readText()

    // AUTO + --console=plain resolves to PLAIN before reaching the compiler.
    build(project.rootDir, "metroEnv", "--console=plain")
    assertThat(envReport()).contains("diagnostics-render-mode = PLAIN")

    // IDE-invoked builds (idea.active) resolve AUTO to PLAIN — IDE build output windows don't
    // render ANSI codes.
    build(project.rootDir, "metroEnv", "-Didea.active=true")
    assertThat(envReport()).contains("diagnostics-render-mode = PLAIN")

    // An explicit value skips AUTO resolution entirely.
    build(project.rootDir, "metroEnv", "--console=plain", "-PdiagnosticsRenderMode=RICH")
    assertThat(envReport()).contains("diagnostics-render-mode = RICH")
  }

  @Test
  fun `diagnosticsRenderMode is not a compilation input`() {
    val testJavaHome = File(System.getProperty("java.home")).invariantSeparatorsPath
    val fixture =
      object :
        MetroProject(
          multiplatform = false,
          additionalGradleProperties = listOf("org.gradle.java.home=$testJavaHome"),
        ) {
        override fun sources() =
          listOf(
            source(
              """
              @DependencyGraph
              interface AppGraph {
                @DependencyGraph.Factory
                fun interface Factory {
                  fun create(@Provides unused: String): AppGraph
                }
              }
              """,
              "AppGraph",
            ),
          )
      }

    val project = fixture.gradleProject

    build(project.rootDir, "compileKotlin", "-PdiagnosticsRenderMode=RICH")

    // Render mode is presentation-only; switching it (IDE vs CLI environments) must not
    // invalidate compilation or split build caches.
    val secondBuild = build(project.rootDir, "compileKotlin", "-PdiagnosticsRenderMode=PLAIN")
    assertThat(secondBuild.task(":compileKotlin")?.outcome)
      .isEqualTo(org.gradle.testkit.runner.TaskOutcome.UP_TO_DATE)
  }

  @Test
  fun `shaded compiler renders rich diagnostics`() {
    val testJavaHome = File(System.getProperty("java.home")).invariantSeparatorsPath
    val fixture =
      object :
        MetroProject(
          multiplatform = false,
          additionalGradleProperties = listOf("org.gradle.java.home=$testJavaHome"),
        ) {
        override fun sources() =
          listOf(
            source(
              """
              interface Dependency

              @Inject
              class Example(val dependency: Dependency)

              @DependencyGraph
              interface AppGraph {
                val example: Example
              }
              """,
              "AppGraph",
            ),
          )
      }

    val result =
      buildAndFail(
        fixture.gradleProject.rootDir,
        "compileKotlin",
        "-PdiagnosticsRenderMode=RICH",
      )

    assertThat(result.output).contains("No binding found for Dependency")
  }

  @Test
  fun `main metadata excludes test compilation and reuses configuration cache`() {
    val testCompilerVersion = getTestCompilerToolingVersion()
    val topLevelFirGenEnabled = testCompilerVersion.supportsTopLevelFirGen()
    val enableKlibParamsCheck =
      testCompilerVersion >= KotlinToolingVersion("2.3.0") &&
        testCompilerVersion < KotlinToolingVersion("2.3.20-Beta2")
    val generateClassesInIrEnabled = testCompilerVersion >= KotlinToolingVersion("2.4.20-dev-6138")
    val omitRedundantMirrors =
      getTestOmitRedundantMirrorsOverride()
        ?: (testCompilerVersion >= KotlinToolingVersion("2.4.0"))
    val privateProviderPropertiesEnabled =
      testCompilerVersion >= KotlinToolingVersion("2.4.20-Beta1")

    val fixture =
      object :
        MetroProject(
          multiplatform = false,
          additionalGradleProperties =
            listOf(
              "org.gradle.configuration-cache=true",
              "org.gradle.configuration-cache.read-only=false",
            ),
        ) {
        override fun sources() =
          listOf(
            source(
              """
              @DependencyGraph
              interface AppGraph {
                val value: String

                @Provides
                fun provideValue(): String = "test"
              }
              """,
              "AppGraph",
            ),
          )
      }

    val project = fixture.gradleProject
    val reports = AnalysisReports.from(project.rootDir, compilationName = "main")

    val taskListing = build(project.rootDir, "tasks", "--all", "--console=plain")
    val taskNames = taskListing.output.lineSequence().map { it.substringBefore(" - ") }.toList()
    assertThat(taskNames)
      .containsAtLeast(
        "generateMainMetroGraphMetadata",
        "analyzeMainMetroGraph",
        "generateMainMetroGraphHtml",
        "generateMetroGraphMetadata",
        "analyzeMetroGraph",
        "generateMetroGraphHtml",
      )
    assertThat(taskListing.tasks.map { it.path }.filter { it.startsWith(":compile") }).isEmpty()

    // Plain console keeps the recorded diagnosticsRenderMode option deterministic.
    val result = build(project.rootDir, "generateMainMetroGraphMetadata", "--console=plain")
    assertThat(result.task(":compileKotlin")).isNotNull()
    assertThat(result.task(":compileTestKotlin")).isNull()
    assertThat(result.output).contains("Configuration cache entry stored")

    val cachedResult = build(project.rootDir, "generateMainMetroGraphMetadata", "--console=plain")
    assertThat(cachedResult.output).contains("Reusing configuration cache")
    assertThat(cachedResult.task(":generateMainMetroGraphMetadata")?.outcome)
      .isEqualTo(TaskOutcome.UP_TO_DATE)
    assertThat(cachedResult.task(":compileTestKotlin")).isNull()

    val metadataFile = reports.graphMetadataFile
    assertTrue(metadataFile.exists(), "Aggregated graph metadata file should exist")

    // TODO add more example outputs here. This'll probably churn a bit
    val content = metadataFile.readText()
    val candidates = bindingExplanations(content).single().flatMap { it.candidates }
    assertTrue(candidates.any { it.reason == BindingReason.SELECTED_EXPLICIT })
    val graphMetadata = reportJson.decodeFromString<AggregatedGraphMetadata>(content)
    val sourceFile = Path(graphMetadata.graphs.single().sourceFile!!)
    assertThat(sourceFile.isAbsolute).isTrue()
    assertThat(sourceFile.name).isEqualTo("AppGraph.kt")
    assertThat(withoutBindingExplanations(content))
      .isEqualTo(
        // language=JSON
        """
        {
          "projectPath": ":",
          "graphCount": 1,
          "graphs": [
            {
              "graph": "test.AppGraph",
              "key": "test/AppGraph",
              "scopes": [],
              "aggregationScopes": [],
              "roots": {
                "accessors": [
                  {
                    "key": "kotlin/String",
                    "renderedKey": "kotlin.String",
                    "name": "value",
                    "isProperty": true,
                    "isDeferrable": false
                  }
                ],
                "injectors": []
              },
              "extensions": {
                "accessors": [],
                "factoryAccessors": [],
                "factoriesImplemented": []
              },
              "config": {
                "debug": false,
                "enabled": true,
                "generateAssistedFactories": false,
                "enableTopLevelFunctionInjection": false,
                "generateContributionHints": true,
                "generateContributionHintsInFir": $topLevelFirGenEnabled,
                "generateClassesInIr": $generateClassesInIrEnabled,
                "enablePrivateProviderProperties": $privateProviderPropertiesEnabled,
                "shrinkUnusedBindings": true,
                "statementsPerInitFun": 25,
                "enableGraphSharding": true,
                "keysPerGraphShard": 2000,
                "mergedSupertypeChunkSize": 0,
                "multibindingChunkSize": 64,
                "multibindingGetterThreshold": 25,
                "forceProviderGetters": false,
                "enableSwitchingProviders": false,
                "publicScopedProviderSeverity": "NONE",
                "nonPublicContributionSeverity": "NONE",
                "optionalBindingBehavior": "DEFAULT",
                "warnOnInjectAnnotationPlacement": true,
                "interopAnnotationsNamedArgSeverity": "NONE",
                "unusedGraphInputsSeverity": "WARN",
                "derivedBindingOverlapSeverity": "NONE",
                "enabledLoggers": [],
                "enableDaggerRuntimeInterop": false,
                "enableGuiceRuntimeInterop": false,
                "maxIrErrorsCount": 20,
                "customProviderTypes": [],
                "customLazyTypes": [],
                "customAssistedAnnotations": [],
                "customAssistedFactoryAnnotations": [],
                "customAssistedInjectAnnotations": [],
                "customBindsAnnotations": [],
                "customContributesToAnnotations": [],
                "customContributesBindingAnnotations": [],
                "customContributesIntoSetAnnotations": [],
                "customGraphExtensionAnnotations": [],
                "customGraphExtensionFactoryAnnotations": [],
                "customElementsIntoSetAnnotations": [],
                "customGraphAnnotations": [],
                "customGraphFactoryAnnotations": [],
                "customInjectAnnotations": [],
                "customIntoMapAnnotations": [],
                "customIntoSetAnnotations": [],
                "customMapKeyAnnotations": [],
                "customMultibindsAnnotations": [],
                "customProvidesAnnotations": [],
                "customQualifierAnnotations": [],
                "customScopeAnnotations": [],
                "customBindingContainerAnnotations": [],
                "enableDaggerAnvilInterop": false,
                "enableFullBindingGraphValidation": false,
                "enableGraphImplClassAsReturnType": false,
                "customOriginAnnotations": [],
                "customOptionalBindingAnnotations": [],
                "contributesAsInject": true,
                "enableKlibParamsCheck": $enableKlibParamsCheck,
                "patchKlibParams": true,
                "forceEnableFirInIde": false,
                "pluginOrderSet": true,
                "compilerVersionAliases": {},
                "parallelThreads": 0,
                "bufferedIcTracking": true,
                "omitRedundantMirrors": $omitRedundantMirrors,
                "fixEmptySmapRanges": false,
                "enableProviderInlining": true,
                "enableFunctionProviders": true,
                "enableSuspendProviders": false,
                "enableDerivedBindings": false,
                "desugaredProviderSeverity": "WARN",
                "enableKClassToClassInterop": false,
                "generateContributionProviders": false,
                "enableCircuitCodegen": false,
                "enableHiltInterop": false,
                "diagnosticsRenderMode": "PLAIN",
                "generateStaticAnnotations": true,
                "enableRuntimeTracing": false,
                "memberNamingStrategy": "DESCRIPTIVE",
                "maxGeneratedClassNameLength": $DEFAULT_MAX_GENERATED_CLASS_NAME_LENGTH,
                "diagnosticLevels": {},
                "companionMode": "COMPANION_OBJECT"
              },
              "stats": {
                "providerFactories": 1,
                "bindsCallables": 0,
                "multibindsCallables": 0,
                "optionalBindings": 0,
                "accessors": 1,
                "injectors": 0,
                "graphExtensionAccessors": 0,
                "graphExtensionFactories": 0,
                "includedGraphs": 0,
                "bindingContainers": 0,
                "dynamicBindings": 0,
                "graphPrivateKeys": 0,
                "publishedBindsKeys": 0,
                "populatedKeys": 2,
                "validatedKeys": 2,
                "reachableKeys": 2,
                "deferredKeys": 0,
                "unusedInputs": 0,
                "providerProperties": 0,
                "scopedProviderProperties": 0,
                "shards": 0,
                "optimizations": {
                  "bindingsPrunedByShrinking": 0,
                  "classConstructorDirectInvocations": 0,
                  "classConstructorNewInstanceCalls": 0,
                  "providerDirectInvocations": 1,
                  "providerNewInstanceCalls": 0,
                  "shardsGenerated": 0,
                  "shardedSupertypes": 0,
                  "shardedInitFunctions": 0,
                  "providerInlines": 0,
                  "providerInlineFallbacks": {
                    "deferredAccess": 0,
                    "unavailableValue": 0
                  }
                }
              },
              "bindings": [
                {
                  "key": "kotlin/String",
                  "renderedKey": "kotlin.String",
                  "bindingKind": "Provided",
                  "isScoped": false,
                  "nameHint": "provideValue",
                  "dependencies": [
                    {
                      "key": "test/AppGraph",
                      "renderedKey": "test.AppGraph",
                      "hasDefault": false
                    }
                  ],
                  "isSynthetic": false,
                  "origin": "AppGraph.kt:10:3",
                  "declaration": "provideValue"
                },
                {
                  "key": "test/AppGraph",
                  "renderedKey": "test.AppGraph",
                  "bindingKind": "BoundInstance",
                  "isScoped": false,
                  "nameHint": "AppGraphProvider",
                  "isGraphInput": false,
                  "dependencies": [],
                  "isSynthetic": false,
                  "origin": "AppGraph.kt:5:1",
                  "declaration": "AppGraph"
                }
              ]
            }
          ]
        }
        """
          .trimIndent(),
      )
  }

  @Test
  fun `graph analysis APIs are available to consuming build scripts`() {
    val fixture =
      object :
        MetroProject(
          multiplatform = false,
          additionalGradleProperties = listOf("org.gradle.kotlin.dsl.allWarningsAsErrors=true"),
        ) {
        override fun StringBuilder.onBuildScript() {
          appendLine(
            """
            @OptIn(
              dev.zacsweers.metro.gradle.ExperimentalMetroGradleApi::class,
              dev.zacsweers.metro.graph.ExperimentalMetroGraphApi::class,
            )
            tasks.register("checkGraphAnalysisApi") {
              doLast {
                val metadata = dev.zacsweers.metro.gradle.analysis.GraphMetadata(
                  graph = "test.AppGraph",
                  key = "test/AppGraph",
                  scopes = emptyList(),
                  aggregationScopes = emptyList(),
                  bindings = listOf(
                    dev.zacsweers.metro.gradle.analysis.BindingMetadata(
                      key = "test/AppGraph",
                      renderedKey = "test.AppGraph",
                      bindingKind = "BoundInstance",
                      isScoped = false,
                      nameHint = "AppGraphProvider",
                      dependencies = emptyList(),
                    )
                  ),
                )
                val graph = dev.zacsweers.metro.gradle.analysis.BindingGraph.from(metadata)
                check(graph.graph.nodes() == setOf("test/AppGraph"))
                check(graph.getBinding("test/AppGraph") == metadata.bindings.single())

                val statistics =
                  dev.zacsweers.metro.gradle.analysis.GraphAnalyzer(graph).computeStatistics()
                check(statistics.totalBindings == 1)
                check(statistics.bindingsByKind == mapOf("BoundInstance" to 1))
                check(statistics.rootBindings == 1)
                check(statistics.leafBindings == 1)
              }
            }
            """
              .trimIndent(),
          )
        }
      }

    val result = build(fixture.gradleProject.rootDir, "checkGraphAnalysisApi")
    assertThat(result.task(":checkGraphAnalysisApi")?.outcome)
      .isEqualTo(org.gradle.testkit.runner.TaskOutcome.SUCCESS)
  }

  @Test
  fun `graph model APIs require their own opt in`() {
    val fixture =
      object :
        MetroProject(
          multiplatform = false,
          additionalGradleProperties = listOf("org.gradle.kotlin.dsl.allWarningsAsErrors=true"),
        ) {
        override fun StringBuilder.onBuildScript() {
          appendLine(
            """
            @OptIn(dev.zacsweers.metro.gradle.ExperimentalMetroGradleApi::class)
            val metadata = dev.zacsweers.metro.gradle.analysis.GraphMetadata(
              graph = "test.AppGraph",
              key = "test/AppGraph",
              scopes = emptyList(),
              aggregationScopes = emptyList(),
              bindings = emptyList(),
            )
            """
              .trimIndent(),
          )
        }
      }

    val result = buildAndFail(fixture.gradleProject.rootDir, "help")
    assertThat(result.output).contains("experimental Metro graph API")
  }

  // https://github.com/ZacSweers/metro/issues/2928
  @Test
  fun `analyzeMetroGraph keeps qualified map bindings distinct`() {
    val fixture =
      object : MetroProject(multiplatform = false) {
        override fun sources() =
          listOf(
            source(
              """
              @Qualifier annotation class MapOne
              @Qualifier annotation class MapTwo

              @DependencyGraph
              interface AppGraph {
                @MapTwo val mapTwo: Map<String, String>
                @MapTwo val mapTwoProvider: () -> Map<String, String>
                @MapTwo val mapTwoLazy: Lazy<Map<String, String>>

                @Provides
                @MapOne
                fun provideMapOne(): Map<String, String> = mapOf("key" to "value")

                @Provides
                @MapTwo
                fun provideMapTwo(@MapOne mapOne: Map<String, String>): Map<String, String> = mapOne
              }
              """,
              "AppGraph",
            ),
          )
      }
    val project = fixture.gradleProject
    val reports = AnalysisReports.from(project.rootDir, compilationName = "main")

    val result = build(project.rootDir, "analyzeMetroGraph")

    assertThat(result.task(":analyzeMainMetroGraph")?.outcome).isEqualTo(TaskOutcome.SUCCESS)
    val metadata =
      reportJson.decodeFromString<AggregatedGraphMetadata>(reports.graphMetadataFile.readText())
    val graph = metadata.graphs.single()
    val mapOne = "@test.MapOne Map<kotlin.String, kotlin.String>"
    val mapTwo = "@test.MapTwo Map<kotlin.String, kotlin.String>"
    assertThat(graph.bindings.map { it.renderedKey })
      .containsExactly("test.AppGraph", mapOne, mapTwo)
    assertThat(
        graph.bindings.single { it.renderedKey == mapTwo }.dependencies.map { it.renderedKey },
      )
      .containsExactly("test.AppGraph", mapOne)
    assertThat(graph.roots!!.accessors.map { it.renderedKey })
      .containsExactly(mapTwo, "Provider<$mapTwo>", "Lazy<$mapTwo>")

    // Keys identify bindings. Wrappers and rendered text don't change them.
    val graphKey = "test/AppGraph"
    val mapOneKey = "@test/MapOne kotlin/collections/Map<kotlin/String,kotlin/String>"
    val mapTwoKey = "@test/MapTwo kotlin/collections/Map<kotlin/String,kotlin/String>"
    assertThat(graph.bindings.map { it.key }).containsExactly(graphKey, mapOneKey, mapTwoKey)
    assertThat(graph.bindings.single { it.key == mapTwoKey }.dependencies.map { it.key })
      .containsExactly(graphKey, mapOneKey)
    assertThat(graph.roots!!.accessors.map { it.key }.distinct()).containsExactly(mapTwoKey)

    val analysis = reportJson.decodeFromString<FullAnalysisReport>(reports.analysisFile.readText())
    val graphAnalysis = analysis.graphs.single()
    assertThat(graphAnalysis.statistics.totalBindings).isEqualTo(3)
    assertThat(
        graphAnalysis.fanAnalysis.highFanOut.single { it.renderedKey == mapTwo }.dependencies,
      )
      .containsExactly(graphKey, mapOneKey)
  }

  @Test
  fun `analyzeMainMetroGraph task for graph with just injectors`() {
    val fixture =
      object : MetroProject(multiplatform = false) {
        override fun sources() =
          listOf(
            source(
              """
              class App : Context {
                @Inject lateinit var exampleClass: ExampleClass
              }

              interface Context

              @DependencyGraph
              interface AppGraph {

                @Binds val App.bindContext: Context

                fun inject(app: App)

                @DependencyGraph.Factory
                fun interface Factory {
                  fun create(@Provides app: App): AppGraph
                }
              }

              @Inject
              class ExampleClass(context: Context)
              """,
              "AppGraph",
            ),
          )
      }

    val project = fixture.gradleProject
    val reports = AnalysisReports.from(project.rootDir, compilationName = "main")

    // Run the graph analysis task
    build(project.rootDir, "analyzeMainMetroGraph")

    val analysisFile = reports.analysisFile
    assertTrue(analysisFile.exists(), "Graph analysis file should exist")

    val content = analysisFile.readText()
    val explanations = bindingExplanations(reports.graphMetadataFile.readText())
    assertTrue(explanations.single().isNotEmpty())
    assertThat(bindingExplanations(content)).isEqualTo(explanations)

    assertThat(withoutBindingExplanations(content))
      .isEqualTo(
        // language=JSON
        """
        {
          "projectPath": ":",
          "graphs": [
            {
              "graphName": "test.AppGraph",
              "statistics": {
                "totalBindings": 4,
                "scopedBindings": 0,
                "unscopedBindings": 4,
                "bindingsByKind": {
                  "Alias": 1,
                  "BoundInstance": 1,
                  "ConstructorInjected": 1,
                  "MembersInjected": 1
                },
                "averageDependencies": 0.75,
                "maxDependencies": 1,
                "maxDependenciesBinding": "dev/zacsweers/metro/MembersInjector<test/App>",
                "rootBindings": 1,
                "leafBindings": 1,
                "multibindingCount": 0,
                "aliasCount": 1
              },
              "longestPath": {
                "longestPathLength": 3,
                "longestPaths": [
                  [
                    "test/ExampleClass",
                    "test/Context",
                    "test/App"
                  ]
                ],
                "averagePathLength": 2.0,
                "pathLengthDistribution": {
                  "1": 1,
                  "3": 1
                }
              },
              "dominator": {
                "dominators": [
                  {
                    "key": "test/ExampleClass",
                    "bindingKind": "ConstructorInjected",
                    "dominatedCount": 2,
                    "dominatedKeys": [
                      "test/App",
                      "test/Context"
                    ],
                    "renderedKey": "test.ExampleClass"
                  },
                  {
                    "key": "test/Context",
                    "bindingKind": "Alias",
                    "dominatedCount": 1,
                    "dominatedKeys": [
                      "test/App"
                    ],
                    "renderedKey": "test.Context"
                  },
                  {
                    "key": "dev/zacsweers/metro/MembersInjector<test/App>",
                    "bindingKind": "MembersInjected",
                    "dominatedCount": 0,
                    "dominatedKeys": [],
                    "renderedKey": "dev.zacsweers.metro.MembersInjector<test.App>"
                  },
                  {
                    "key": "test/App",
                    "bindingKind": "BoundInstance",
                    "dominatedCount": 0,
                    "dominatedKeys": [],
                    "renderedKey": "test.App"
                  }
                ]
              },
              "centrality": {
                "centralityScores": [
                  {
                    "key": "test/Context",
                    "bindingKind": "Alias",
                    "betweennessCentrality": 2.0,
                    "normalizedCentrality": 1.0,
                    "renderedKey": "test.Context"
                  },
                  {
                    "key": "test/ExampleClass",
                    "bindingKind": "ConstructorInjected",
                    "betweennessCentrality": 2.0,
                    "normalizedCentrality": 1.0,
                    "renderedKey": "test.ExampleClass"
                  },
                  {
                    "key": "test/App",
                    "bindingKind": "BoundInstance",
                    "betweennessCentrality": 0.0,
                    "normalizedCentrality": 0.0,
                    "renderedKey": "test.App"
                  },
                  {
                    "key": "dev/zacsweers/metro/MembersInjector<test/App>",
                    "bindingKind": "MembersInjected",
                    "betweennessCentrality": 0.0,
                    "normalizedCentrality": 0.0,
                    "renderedKey": "dev.zacsweers.metro.MembersInjector<test.App>"
                  }
                ]
              },
              "fanAnalysis": {
                "bindings": [
                  {
                    "key": "dev/zacsweers/metro/MembersInjector<test/App>",
                    "bindingKind": "MembersInjected",
                    "fanIn": 0,
                    "fanOut": 1,
                    "dependents": [],
                    "dependencies": [],
                    "renderedKey": "dev.zacsweers.metro.MembersInjector<test.App>"
                  },
                  {
                    "key": "test/App",
                    "bindingKind": "BoundInstance",
                    "fanIn": 1,
                    "fanOut": 0,
                    "dependents": [],
                    "dependencies": [],
                    "renderedKey": "test.App"
                  },
                  {
                    "key": "test/Context",
                    "bindingKind": "Alias",
                    "fanIn": 1,
                    "fanOut": 1,
                    "dependents": [],
                    "dependencies": [],
                    "renderedKey": "test.Context"
                  },
                  {
                    "key": "test/ExampleClass",
                    "bindingKind": "ConstructorInjected",
                    "fanIn": 1,
                    "fanOut": 1,
                    "dependents": [],
                    "dependencies": [],
                    "renderedKey": "test.ExampleClass"
                  }
                ],
                "highFanIn": [
                  {
                    "key": "test/App",
                    "bindingKind": "BoundInstance",
                    "fanIn": 1,
                    "fanOut": 0,
                    "dependents": [
                      "test/Context"
                    ],
                    "dependencies": [],
                    "renderedKey": "test.App"
                  },
                  {
                    "key": "test/Context",
                    "bindingKind": "Alias",
                    "fanIn": 1,
                    "fanOut": 1,
                    "dependents": [
                      "test/ExampleClass"
                    ],
                    "dependencies": [
                      "test/App"
                    ],
                    "renderedKey": "test.Context"
                  },
                  {
                    "key": "test/ExampleClass",
                    "bindingKind": "ConstructorInjected",
                    "fanIn": 1,
                    "fanOut": 1,
                    "dependents": [
                      "dev/zacsweers/metro/MembersInjector<test/App>"
                    ],
                    "dependencies": [
                      "test/Context"
                    ],
                    "renderedKey": "test.ExampleClass"
                  },
                  {
                    "key": "dev/zacsweers/metro/MembersInjector<test/App>",
                    "bindingKind": "MembersInjected",
                    "fanIn": 0,
                    "fanOut": 1,
                    "dependents": [],
                    "dependencies": [
                      "test/ExampleClass"
                    ],
                    "renderedKey": "dev.zacsweers.metro.MembersInjector<test.App>"
                  }
                ],
                "highFanOut": [
                  {
                    "key": "dev/zacsweers/metro/MembersInjector<test/App>",
                    "bindingKind": "MembersInjected",
                    "fanIn": 0,
                    "fanOut": 1,
                    "dependents": [],
                    "dependencies": [
                      "test/ExampleClass"
                    ],
                    "renderedKey": "dev.zacsweers.metro.MembersInjector<test.App>"
                  },
                  {
                    "key": "test/Context",
                    "bindingKind": "Alias",
                    "fanIn": 1,
                    "fanOut": 1,
                    "dependents": [
                      "test/ExampleClass"
                    ],
                    "dependencies": [
                      "test/App"
                    ],
                    "renderedKey": "test.Context"
                  },
                  {
                    "key": "test/ExampleClass",
                    "bindingKind": "ConstructorInjected",
                    "fanIn": 1,
                    "fanOut": 1,
                    "dependents": [
                      "dev/zacsweers/metro/MembersInjector<test/App>"
                    ],
                    "dependencies": [
                      "test/Context"
                    ],
                    "renderedKey": "test.ExampleClass"
                  },
                  {
                    "key": "test/App",
                    "bindingKind": "BoundInstance",
                    "fanIn": 1,
                    "fanOut": 0,
                    "dependents": [
                      "test/Context"
                    ],
                    "dependencies": [],
                    "renderedKey": "test.App"
                  }
                ],
                "averageFanIn": 0.75,
                "averageFanOut": 0.75
              },
              "pathsToRoot": {
                "rootKey": "",
                "paths": {}
              }
            }
          ]
        }
        """
          .trimIndent(),
      )

    build(project.rootDir, "generateMainMetroGraphHtml")

    val htmlFile = reports.htmlFileForGraph("test.AppGraph")
    assertTrue(htmlFile.exists(), "Graph HTML file should exist")
  }

  /** Aggregate tasks preserve each compilation's report chain and output directory. */
  @Test
  fun `aggregate report tasks include all compilations and reuse configuration cache`() {
    val fixture =
      object :
        MetroProject(
          multiplatform = false,
          additionalGradleProperties =
            listOf(
              "org.gradle.configuration-cache=true",
              "org.gradle.configuration-cache.read-only=false",
            ),
        ) {
        override fun sources() =
          listOf(
            source(
              """
              @DependencyGraph
              interface AppGraph
              """,
              "AppGraph",
            ),
            dev.zacsweers.metro.gradle.source(
              """
              @DependencyGraph
              interface TestGraph
              """,
              "TestGraph",
              sourceSet = "test",
            ),
          )
      }

    val project = fixture.gradleProject
    val mainReports = AnalysisReports.from(project.rootDir, compilationName = "main")
    val testReports = AnalysisReports.from(project.rootDir, compilationName = "test")
    val compilations = listOf("Main", "Test")

    val metadataResult = build(project.rootDir, "generateMetroGraphMetadata", "--console=plain")
    assertThat(metadataResult.task(":generateMetroGraphMetadata")).isNotNull()
    assertThat(metadataResult.task(":compileKotlin")).isNotNull()
    assertThat(metadataResult.task(":compileTestKotlin")).isNotNull()
    for (compilation in compilations) {
      assertThat(metadataResult.task(":generate${compilation}MetroGraphMetadata")?.outcome)
        .isEqualTo(TaskOutcome.SUCCESS)
      assertThat(metadataResult.task(":analyze${compilation}MetroGraph")).isNull()
      assertThat(metadataResult.task(":generate${compilation}MetroGraphHtml")).isNull()
    }
    val mainMetadata = mainReports.graphMetadataFile.readText()
    val testMetadata = testReports.graphMetadataFile.readText()
    assertThat(mainMetadata).contains("test.AppGraph")
    assertThat(mainMetadata).doesNotContain("test.TestGraph")
    assertThat(testMetadata).contains("test.TestGraph")
    assertThat(testMetadata).doesNotContain("test.AppGraph")

    val analysisResult = build(project.rootDir, "analyzeMetroGraph", "--console=plain")
    assertThat(analysisResult.task(":analyzeMetroGraph")).isNotNull()
    for (compilation in compilations) {
      assertThat(analysisResult.task(":analyze${compilation}MetroGraph")?.outcome)
        .isEqualTo(TaskOutcome.SUCCESS)
      assertThat(analysisResult.task(":generate${compilation}MetroGraphHtml")).isNull()
    }
    assertTrue(mainReports.analysisFile.exists())
    assertTrue(testReports.analysisFile.exists())

    val htmlResult = build(project.rootDir, "generateMetroGraphHtml", "--console=plain")
    assertThat(htmlResult.task(":generateMetroGraphHtml")).isNotNull()
    for (compilation in compilations) {
      assertThat(htmlResult.task(":generate${compilation}MetroGraphHtml")?.outcome)
        .isEqualTo(TaskOutcome.SUCCESS)
    }
    assertThat(htmlResult.output).contains("Configuration cache entry stored")
    assertTrue(mainReports.htmlFileForGraph("test.AppGraph").exists())
    assertFalse(mainReports.htmlFileForGraph("test.TestGraph").exists())
    assertTrue(testReports.htmlFileForGraph("test.TestGraph").exists())
    assertFalse(testReports.htmlFileForGraph("test.AppGraph").exists())

    val cachedResult = build(project.rootDir, "generateMetroGraphHtml", "--console=plain")
    assertThat(cachedResult.output).contains("Reusing configuration cache")
    for (compilation in compilations) {
      assertThat(cachedResult.task(":generate${compilation}MetroGraphMetadata")?.outcome)
        .isEqualTo(TaskOutcome.UP_TO_DATE)
      assertThat(cachedResult.task(":analyze${compilation}MetroGraph")?.outcome)
        .isEqualTo(TaskOutcome.UP_TO_DATE)
      assertThat(cachedResult.task(":generate${compilation}MetroGraphHtml")?.outcome)
        .isEqualTo(TaskOutcome.UP_TO_DATE)
    }
    assertThat(mainReports.graphMetadataFile.readText()).isEqualTo(mainMetadata)
    assertThat(testReports.graphMetadataFile.readText()).isEqualTo(testMetadata)
  }

  /** Project isolation rejects cross-project task access when configuring the aggregates. */
  @Test
  fun `aggregate report tasks support isolated projects and reuse configuration cache`() {
    val fixture =
      object :
        MetroProject(
          multiplatform = false,
          additionalGradleProperties =
            listOf(
              "org.gradle.configuration-cache=true",
              "org.gradle.configuration-cache.read-only=false",
            ),
        ) {
        override fun buildGradleProject() = multiModuleProject {
          root { sources(graphSources("app")) }
          subproject("lib") { sources(graphSources("lib")) }
        }

        /** Distinct packages make accidental report sharing between projects visible. */
        private fun graphSources(packageName: String) =
          listOf(
            source(
              """
              @DependencyGraph
              interface AppGraph
              """,
              "AppGraph",
              packageName = packageName,
            ),
            dev.zacsweers.metro.gradle.source(
              """
              @DependencyGraph
              interface TestGraph
              """,
              "TestGraph",
              packageName = packageName,
              sourceSet = "test",
            ),
          )
      }

    val project = fixture.gradleProject
    val aggregateTasks =
      listOf("generateMetroGraphMetadata", "analyzeMetroGraph", "generateMetroGraphHtml")
    val arguments =
      (aggregateTasks + listOf("--isolated-projects", "--console=plain")).toTypedArray()
    val result = build(project.rootDir, *arguments)
    assertThat(result.output).contains("Configuration cache entry stored")

    val cachedResult = build(project.rootDir, *arguments)
    assertThat(cachedResult.output).contains("Reusing configuration cache")

    for ((module, packageName) in mapOf("" to "app", "lib" to "lib")) {
      val projectPath = ":$module"
      val taskPrefix =
        if (module.isEmpty()) {
          ":"
        } else {
          "$projectPath:"
        }
      for (task in aggregateTasks) {
        assertThat(result.task("$taskPrefix$task")).isNotNull()
        assertThat(cachedResult.task("$taskPrefix$task")).isNotNull()
      }
      for ((compilation, graphName) in mapOf("Main" to "AppGraph", "Test" to "TestGraph")) {
        val reportTasks =
          listOf(
            "generate${compilation}MetroGraphMetadata",
            "analyze${compilation}MetroGraph",
            "generate${compilation}MetroGraphHtml",
          )
        for (task in reportTasks) {
          assertThat(result.task("$taskPrefix$task")?.outcome).isEqualTo(TaskOutcome.SUCCESS)
          assertThat(cachedResult.task("$taskPrefix$task")?.outcome)
            .isEqualTo(TaskOutcome.UP_TO_DATE)
        }

        val reports =
          AnalysisReports.from(
            project.rootDir.resolve(module),
            compilationName = compilation.lowercase(),
          )
        val graphFqName = "$packageName.$graphName"
        for ((file, graphKey) in
          listOf(reports.graphMetadataFile to "graph", reports.analysisFile to "graphName")) {
          val report = reportJson.parseToJsonElement(file.readText()).jsonObject
          assertThat(report.getValue("projectPath")).isEqualTo(JsonPrimitive(projectPath))
          val graphs = report.getValue("graphs").jsonArray
          assertThat(graphs).hasSize(1)
          assertThat(graphs.single().jsonObject.getValue(graphKey))
            .isEqualTo(JsonPrimitive(graphFqName))
        }
        assertTrue(reports.htmlFileForGraph(graphFqName).exists())
      }
    }
  }

  @Test
  fun `multiplatform report tasks compile only their selected target and isolate outputs`() {
    val fixture =
      object : MetroProject(multiplatform = true, reportsEnabled = true) {
        override fun sources() =
          listOf(
            source(
              """
              @DependencyGraph
              interface AppGraph
              """,
              "AppGraph",
            ),
          )

        override fun buildGradleProject(): GradleProject {
          val projectSources = sources()
          return newGradleProjectBuilder(DslKind.KOTLIN)
            .withRootProject {
              sources = projectSources
              withBuildScript {
                plugins(
                  GradlePlugins.Kotlin.multiplatform(),
                  GradlePlugins.agpKmp,
                  GradlePlugins.metro,
                )
                withKotlin(
                  """
                    kotlin {
                      jvm()

                      android {
                        namespace = "com.example.test"
                        minSdk = 36
                        compileSdk = ${System.getProperty("metro.androidCompileSdk")}
                      }
                    }

                    ${buildMetroBlock()}
                  """
                    .trimIndent(),
                )
              }

              withMetroSettings()

              val androidHome = System.getProperty("metro.androidHome")
              assumeTrue(androidHome != null) // skip if environment not set up for Android
              // Use invariantSeparatorsPath for cross-platform .properties file compatibility
              val sdkDir = File(androidHome).invariantSeparatorsPath
              withFile("local.properties", "sdk.dir=$sdkDir")
            }
            .write()
        }
      }

    val project = fixture.gradleProject
    val jvmReports =
      AnalysisReports.from(project.rootDir, compilationName = "main", targetName = "jvm")
    val androidReports =
      AnalysisReports.from(project.rootDir, compilationName = "main", targetName = "android")
    val reportingDir = project.rootDir.toPath().resolve("build/tmp/metro/reporting")

    val jvmResult = build(project.rootDir, "generateJvmMainMetroGraphHtml", "--console=plain")
    assertThat(jvmResult.task(":generateJvmMainMetroGraphMetadata")?.outcome)
      .isEqualTo(TaskOutcome.SUCCESS)
    assertThat(jvmResult.task(":analyzeJvmMainMetroGraph")?.outcome).isEqualTo(TaskOutcome.SUCCESS)
    assertThat(jvmResult.task(":generateJvmMainMetroGraphHtml")?.outcome)
      .isEqualTo(TaskOutcome.SUCCESS)
    assertThat(
        jvmResult.tasks.map { it.path }.filter { it.startsWith(":compile") && "Kotlin" in it },
      )
      .containsExactly(":compileKotlinJvm")
    assertTrue(reportingDir.resolve("jvm/main").exists())
    assertFalse(reportingDir.resolve("android/main").exists())
    assertTrue(jvmReports.graphMetadataFile.exists())
    assertTrue(jvmReports.analysisFile.exists())
    assertTrue(jvmReports.htmlFileForGraph("test.AppGraph").exists())
    assertFalse(androidReports.reportsDir.exists())
    val jvmMetadata = jvmReports.graphMetadataFile.readText()

    val androidResult =
      build(project.rootDir, "generateAndroidMainMetroGraphHtml", "--console=plain")
    assertThat(androidResult.task(":generateAndroidMainMetroGraphMetadata")?.outcome)
      .isEqualTo(TaskOutcome.SUCCESS)
    assertThat(androidResult.task(":analyzeAndroidMainMetroGraph")?.outcome)
      .isEqualTo(TaskOutcome.SUCCESS)
    assertThat(androidResult.task(":generateAndroidMainMetroGraphHtml")?.outcome)
      .isEqualTo(TaskOutcome.SUCCESS)
    assertThat(androidResult.task(":compileKotlinJvm")).isNull()
    assertThat(androidResult.task(":compileTestKotlinJvm")).isNull()
    assertTrue(reportingDir.resolve("android/main").exists())
    assertTrue(androidReports.graphMetadataFile.exists())
    assertTrue(androidReports.analysisFile.exists())
    assertTrue(androidReports.htmlFileForGraph("test.AppGraph").exists())
    assertThat(jvmReports.graphMetadataFile.readText()).isEqualTo(jvmMetadata)
  }

  @Test
  fun `Android report tasks compile only their selected flavor and build type`() {
    val fixture =
      object : MetroProject(multiplatform = false) {
        override fun sources() =
          listOf(
            source(
              """
              @DependencyGraph
              interface AppGraph
              """,
              "AppGraph",
            ),
            dev.zacsweers.metro.gradle.source(
              """
              @DependencyGraph
              interface InternalGraph
              """,
              "InternalGraph",
              sourceSet = "internal",
            ),
            dev.zacsweers.metro.gradle.source(
              """
              @DependencyGraph
              interface StoreGraph
              """,
              "StoreGraph",
              sourceSet = "store",
            ),
          )

        override fun buildGradleProject(): GradleProject {
          val projectSources = sources()
          return newGradleProjectBuilder(DslKind.KOTLIN)
            .withRootProject {
              sources = projectSources
              withBuildScript {
                plugins(
                  Plugin("com.android.application", System.getProperty("metro.agpVersion")),
                  // Parcelize registers Metro with AGP's built-in Kotlin compilation support.
                  Plugin("org.jetbrains.kotlin.plugin.parcelize", getTestCompilerVersion()),
                  GradlePlugins.metro,
                )
                withKotlin(
                  """
                  android {
                    namespace = "test"
                    compileSdk = ${System.getProperty("metro.androidCompileSdk")}
                    flavorDimensions += "distribution"
                    productFlavors {
                      create("internal") { dimension = "distribution" }
                      create("store") { dimension = "distribution" }
                    }
                  }

                  ${buildMetroBlock()}
                  """
                    .trimIndent(),
                )
              }
              withMetroSettings()

              val androidHome = System.getProperty("metro.androidHome")
              assumeTrue(androidHome != null)
              val sdkDir = File(androidHome).invariantSeparatorsPath
              withFile("local.properties", "sdk.dir=$sdkDir")
            }
            .write()
        }
      }

    val project = fixture.gradleProject
    val internalReports = AnalysisReports.from(project.rootDir, compilationName = "internalDebug")
    val storeReports = AnalysisReports.from(project.rootDir, compilationName = "storeRelease")

    val internalResult =
      build(project.rootDir, "generateInternalDebugMetroGraphHtml", "--console=plain")
    assertThat(internalResult.tasks.map { it.path }.filter { it.endsWith("Kotlin") })
      .containsExactly(":compileInternalDebugKotlin")
    assertThat(internalResult.task(":generateInternalDebugMetroGraphMetadata")?.outcome)
      .isEqualTo(TaskOutcome.SUCCESS)
    assertThat(internalResult.task(":analyzeInternalDebugMetroGraph")?.outcome)
      .isEqualTo(TaskOutcome.SUCCESS)
    assertThat(internalResult.task(":generateInternalDebugMetroGraphHtml")?.outcome)
      .isEqualTo(TaskOutcome.SUCCESS)
    assertTrue(internalReports.analysisFile.exists())
    assertTrue(internalReports.htmlFileForGraph("test.InternalGraph").exists())
    assertFalse(storeReports.reportsDir.exists())
    val internalMetadata = internalReports.graphMetadataFile.readText()
    assertThat(internalMetadata).contains("test.InternalGraph")
    assertThat(internalMetadata).doesNotContain("test.StoreGraph")

    val storeResult =
      build(project.rootDir, "generateStoreReleaseMetroGraphHtml", "--console=plain")
    assertThat(storeResult.tasks.map { it.path }.filter { it.endsWith("Kotlin") })
      .containsExactly(":compileStoreReleaseKotlin")
    assertTrue(storeReports.analysisFile.exists())
    assertTrue(storeReports.htmlFileForGraph("test.StoreGraph").exists())
    val storeMetadata = storeReports.graphMetadataFile.readText()
    assertThat(storeMetadata).contains("test.StoreGraph")
    assertThat(storeMetadata).doesNotContain("test.InternalGraph")
    assertThat(internalReports.graphMetadataFile.readText()).isEqualTo(internalMetadata)
  }

  @Test
  fun `aggregate report tasks do not compile when reportsDestination is not present`() {
    val fixture =
      object : MetroProject(multiplatform = false, reportsEnabled = false) {
        override fun sources() =
          listOf(
            source(
              """
              @DependencyGraph
              interface AppGraph
              """,
              "AppGraph",
            ),
          )
      }

    val project = fixture.gradleProject
    val result =
      build(
        project.rootDir,
        "generateMetroGraphMetadata",
        "analyzeMetroGraph",
        "generateMetroGraphHtml",
        "--console=plain",
      )

    assertThat(result.task(":generateMetroGraphMetadata")).isNotNull()
    assertThat(result.task(":analyzeMetroGraph")).isNotNull()
    assertThat(result.task(":generateMetroGraphHtml")).isNotNull()
    for (compilation in listOf("Main", "Test")) {
      assertThat(result.task(":generate${compilation}MetroGraphMetadata")?.outcome)
        .isEqualTo(TaskOutcome.SKIPPED)
      assertThat(result.task(":analyze${compilation}MetroGraph")?.outcome)
        .isEqualTo(TaskOutcome.SKIPPED)
      assertThat(result.task(":generate${compilation}MetroGraphHtml")?.outcome)
        .isEqualTo(TaskOutcome.SKIPPED)
    }
    assertThat(result.tasks.map { it.path }.filter { it.startsWith(":compile") }).isEmpty()

    val reportingDir = project.rootDir.toPath().resolve("build/tmp/metro/reporting")
    assertFalse(reportingDir.exists())
  }
}
