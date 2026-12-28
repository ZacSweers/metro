// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.gradle.incremental

import com.autonomousapps.kit.GradleProject
import com.autonomousapps.kit.gradle.Dependency
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import dev.zacsweers.metro.gradle.KmpTarget
import dev.zacsweers.metro.gradle.MetroProject
import dev.zacsweers.metro.gradle.classLoader
import java.net.URLClassLoader
import org.gradle.testkit.runner.TaskOutcome
import org.junit.Test

/**
 * Verifies that graphs pick up changes to Hilt's `@AggregatedDeps` markers in upstream modules.
 *
 * The upstream module holds hand-written markers and stubs for Hilt's annotation and component, so
 * it doesn't need Hilt. Only the consumer applies Metro with Hilt interop.
 */
class HiltAggregatedDepsICTests :
  BaseIncrementalCompilationTest(KmpTarget.JVM, requiresMultiplatformIc = false) {

  @Test
  fun restoringMissingComponentUpdatesAutomaticGraph() {
    checkRestoredClass("dagger/hilt/components/SingletonComponent.kt")
  }

  @Test
  fun restoringMissingComponentUpdatesExplicitGraph() {
    checkRestoredClass("dagger/hilt/components/SingletonComponent.kt", explicit = true)
  }

  @Test
  fun restoringMissingEntryPointUpdatesAutomaticGraph() {
    checkRestoredClass("test/InitialEntryPoint.kt")
  }

  @Test
  fun restoringMissingEntryPointUpdatesExplicitGraph() {
    checkRestoredClass("test/InitialEntryPoint.kt", explicit = true)
  }

  private fun checkRestoredClass(path: String, explicit: Boolean = false) {
    val fixture = HiltMarkersProject()
    if (explicit) {
      fixture.configureHilt("""declarations("test.InitialEntryPoint")""")
    } else {
      fixture.configureHilt()
    }

    val project = fixture.gradleProject
    val source = project.libSource(path)
    val original = source.readText()
    check(source.delete())
    compileAndAssertMerged(project)

    // Only the referenced class changes. The marker stays on the classpath.
    source.writeText(original)
    compileAndAssertMerged(project, "test.InitialEntryPoint")
    project.assertMatchesCleanBuild()

    check(source.delete())
    compileAndAssertMerged(project)
    project.assertMatchesCleanBuild()
  }

  @Test
  fun changingWrappedEntryPointQualifierUpdatesAutomaticGraph() {
    checkWrappedEntryPointQualifier(explicit = false)
  }

  @Test
  fun changingWrappedEntryPointQualifierUpdatesExplicitGraph() {
    checkWrappedEntryPointQualifier(explicit = true)
  }

  private fun checkWrappedEntryPointQualifier(explicit: Boolean) {
    val fixture = HiltMarkersProject()
    if (explicit) {
      fixture.configureHilt("""declarations("test.Hidden")""")
    }

    val project = fixture.gradleProject
    val root = project.rootDir
    root
      .resolve("lib/build.gradle.kts")
      .appendText("\ndependencies { implementation(\"javax.inject:javax.inject:1\") }\n")
    root
      .resolve("build.gradle.kts")
      .appendText("\nkotlin.compilerOptions.freeCompilerArgs.add(\"-Xverify-ir=error\")\n")
    project.libSource("dagger/hilt/codegen/OriginatingElement.kt").apply {
      parentFile.mkdirs()
      writeText("package dagger.hilt.codegen\nannotation class OriginatingElement")
    }
    val entry = project.libSource("test/Hidden.kt")
    val original =
      """
      package test

      internal interface Hidden {
        @get:javax.inject.Named("a") val value: Int
      }
      """
        .trimIndent()
    entry.writeText(original)
    root.resolve("lib/src/main/java/test/HiltWrapper_Hidden.java").apply {
      parentFile.mkdirs()
      writeText(
        """
        package test;

        @dagger.hilt.codegen.OriginatingElement
        public interface HiltWrapper_Hidden extends Hidden {}
        """
          .trimIndent(),
      )
    }
    project.addEntryPointMarker("HiltWrapper_Hidden")
    root
      .resolve("src/main/kotlin/test/AppGraph.kt")
      .writeText(
        """
        package test

        import dev.zacsweers.metro.*
        import javax.inject.Named
        import javax.inject.Singleton

        @DependencyGraph(Singleton::class)
        interface AppGraph {
          @Provides @Named("a") fun a(): Int = 1
          @Provides @Named("b") fun b(): Int = 2
        }

        fun read(): Int = createGraph<AppGraph>().value
        """
          .trimIndent(),
      )

    fun read(): Any {
      val classes =
        listOf(
          "build/classes/kotlin/main",
          "lib/build/classes/kotlin/main",
          "lib/build/classes/java/main",
        )
      val urls = classes.map { root.resolve(it).toURI().toURL() }.toTypedArray()
      return URLClassLoader(urls, javaClass.classLoader).use {
        it.loadClass("test.AppGraphKt").getMethod("read").invoke(null)
      }
    }

    project.compileKotlin(task = ":compileKotlin")
    assertThat(read()).isEqualTo(1)
    project.assertCompilationUpToDate()

    // The wrapper, marker and method signature stay unchanged.
    entry.writeText(original.replace("\"a\"", "\"b\""))
    project.compileKotlin(task = ":compileKotlin")
    assertThat(read()).isEqualTo(2)
    project.compileKotlin(task = "clean", args = arrayOf(":compileKotlin", "--no-build-cache"))
    assertThat(read()).isEqualTo(2)
  }

  @Test
  fun disablingTransformsOnlyMergesListedUpstreamDeclarations() {
    val fixture = HiltMarkersProject()
    val project = fixture.gradleProject
    fixture.configureHilt("enableArtifactTransforms.set(false)")
    compileAndAssertMerged(project)
    project.assertCompilationUpToDate()

    project.addOtherEntryPoint()
    project.addEntryPointMarker("OtherEntryPoint")
    fixture.configureHilt(
      """
      enableArtifactTransforms.set(false)
      declarations("test.OtherEntryPoint")
      """,
    )
    compileAndAssertMerged(project, "test.OtherEntryPoint")
    project.assertMatchesCleanBuild()
  }

  @Test
  fun disablingHiltAlsoDisablesImplicitDaggerInterop() {
    val fixture = HiltMarkersProject()
    val project = fixture.gradleProject
    fixture.configureHilt("enabled.set(false)")
    project.rootDir
      .resolve("build.gradle.kts")
      .appendText(
        """

      dependencies { implementation("javax.inject:javax.inject:1") }
      check(!metro.interop.enableDaggerRuntimeInterop.get())
      check(!metro.interop.includeDaggerAnnotations.get())
      check(!metro.interop.includeJavaxAnnotations.get())
      check(!metro.interop.includeJakartaAnnotations.get())
      """,
      )
    compileAndAssertMerged(project)
  }

  @Test
  fun disablingHiltPreservesExplicitDaggerInterop() {
    val fixture = HiltMarkersProject()
    val project = fixture.gradleProject
    fixture.configureHilt("enabled.set(false)")
    project.rootDir
      .resolve("build.gradle.kts")
      .appendText(
        """

      metro { interop { includeDagger() } }
      check(metro.interop.enableDaggerRuntimeInterop.get())
      check(metro.interop.includeDaggerAnnotations.get())
      """,
      )
    compileAndAssertMerged(project)
    project.assertCompilationUpToDate()
  }

  @Test
  fun legacyAnnotationFlagControlsTheSameHiltBlock() {
    val fixture = HiltMarkersProject()
    fixture.configureHilt()
    val project = fixture.gradleProject
    project.rootDir
      .resolve("build.gradle.kts")
      .appendText(
        """

      metro {
        interop {
          includeDagger()
          includeHiltAnnotations.set(false)
          check(!hilt.enabled.get())
        }
      }
      """,
      )
    compileAndAssertMerged(project)

    fixture.configureHilt()
    compileAndAssertMerged(project, "test.InitialEntryPoint")
  }

  @Test
  fun automaticDiscoveryHandlesInitiallyMissingJar() {
    val project = HiltMarkersProject().gradleProject
    project.rootDir
      .resolve("build.gradle.kts")
      .appendText(
        "\ndependencies { implementation(files(\"generated.jar\")) }\n",
      )
    val name = "hilt_aggregated_deps/_test_InitialEntryPoint"
    compileAndAssertMerged(project, "test.InitialEntryPoint")
    val bytes = project.rootDir.resolve("lib/build/classes/kotlin/main/$name.class").readBytes()
    project.libSource("$name.kt").delete()
    compileAndAssertMerged(project)

    val jar = project.rootDir.resolve("generated.jar")
    java.util.jar.JarOutputStream(jar.outputStream()).use { output ->
      output.putNextEntry(java.util.jar.JarEntry("$name.class"))
      output.write(bytes)
      output.closeEntry()
    }
    compileAndAssertMerged(project, "test.InitialEntryPoint")

    check(jar.delete())
    compileAndAssertMerged(project)
  }

  @Test
  fun listedDeclarationPicksUpMarkerAddedAfterFirstBuild() {
    val fixture = HiltMarkersProject()
    fixture.configureHilt("""declarations("test.InitialEntryPoint", "test.OtherEntryPoint")""")
    val project = fixture.gradleProject
    project.addOtherEntryPoint()
    compileAndAssertMerged(project, "test.InitialEntryPoint")
    project.assertCompilationUpToDate()

    val marker = project.addEntryPointMarker("OtherEntryPoint")
    compileAndAssertMerged(project, "test.InitialEntryPoint", "test.OtherEntryPoint")

    marker.delete()
    compileAndAssertMerged(project, "test.InitialEntryPoint")
    project.assertMatchesCleanBuild()
  }

  @Test
  fun unlistedMarkerStaysOutOfIncrementalAndCleanGraphs() {
    val fixture = HiltMarkersProject()
    fixture.configureHilt("""declarations("test.InitialEntryPoint")""")
    val project = fixture.gradleProject
    project.addOtherEntryPoint()
    compileAndAssertMerged(project, "test.InitialEntryPoint")

    val marker = project.addEntryPointMarker("OtherEntryPoint")
    project.compileKotlin(task = ":compileKotlin")
    assertThat(project.mergedEntryPoints()).isEqualTo(listOf("test.InitialEntryPoint"))
    project.assertMatchesCleanBuild()

    marker.delete()
    project.compileKotlin(task = ":compileKotlin")
    assertThat(project.mergedEntryPoints()).isEqualTo(listOf("test.InitialEntryPoint"))
  }

  @Test
  fun editingAndClearingDeclarationsUpdatesGraphWithoutSourceChanges() {
    val fixture = HiltMarkersProject()
    val project = fixture.gradleProject
    project.addOtherEntryPoint()
    project.addEntryPointMarker("OtherEntryPoint")
    fixture.configureHilt("""declarations("test.InitialEntryPoint")""")
    compileAndAssertMerged(project, "test.InitialEntryPoint")

    fixture.configureHilt("""declarations("test.OtherEntryPoint")""")
    compileAndAssertMerged(project, "test.OtherEntryPoint")

    fixture.configureHilt("declarations()")
    compileAndAssertMerged(project)
    project.assertMatchesCleanBuild()
  }

  @Test
  fun emptySelectionDropsAutomaticallyDiscoveredMarkers() {
    val fixture = HiltMarkersProject()
    fixture.configureHilt()
    val project = fixture.gradleProject
    compileAndAssertMerged(project, "test.InitialEntryPoint")

    fixture.configureHilt("declarations()")
    compileAndAssertMerged(project)
    project.assertMatchesCleanBuild()
  }

  @Test
  fun switchingToAutomaticDiscoveryPicksUpExistingAndNewMarkers() {
    val fixture = HiltMarkersProject()
    fixture.configureHilt("declarations()")
    val project = fixture.gradleProject
    project.addOtherEntryPoint()
    compileAndAssertMerged(project)

    fixture.configureHilt()
    compileAndAssertMerged(project, "test.InitialEntryPoint")
    project.assertCompilationUpToDate()

    project.addEntryPointMarker("OtherEntryPoint")
    compileAndAssertMerged(project, "test.InitialEntryPoint", "test.OtherEntryPoint")
    project.assertMatchesCleanBuild()
  }

  @Test
  fun ambiguousDeclarationsReportBothNamesAndRecoverAfterCorrection() {
    val fixture = HiltMarkersProject()
    val project = fixture.gradleProject
    project
      .libSource("test/Outer.kt")
      .writeText(
        """
        package test

        class Outer { interface NestedEntryPoint }
        interface Outer_NestedEntryPoint
        """
          .trimIndent(),
      )
    project.addEntryPointMarker("Outer.NestedEntryPoint")
    fixture.configureHilt(
      """declarations("test.Outer.NestedEntryPoint", "test.Outer_NestedEntryPoint")""",
    )

    val failure = project.compileKotlinAndFail(task = ":compileKotlin")
    assertThat(failure.output).contains("Ambiguous Hilt declarations")
    assertThat(failure.output).contains("test.Outer.NestedEntryPoint")
    assertThat(failure.output).contains("test.Outer_NestedEntryPoint")

    fixture.configureHilt("""declarations("test.Outer_NestedEntryPoint")""")
    compileAndAssertMerged(project)

    fixture.configureHilt("""declarations("test.Outer.NestedEntryPoint")""")
    compileAndAssertMerged(project, "test.Outer\$NestedEntryPoint")
  }

  @Test
  fun addingFirstJavaMarkerPicksUpExistingEntryPoint() {
    val project = HiltMarkersProject().gradleProject
    project.libSource("hilt_aggregated_deps/_test_InitialEntryPoint.kt").delete()
    compileAndAssertMerged(project)

    // Hilt processors can add a marker without changing the entry point itself.
    val marker =
      project.rootDir.resolve("lib/src/main/java/hilt_aggregated_deps/_test_InitialEntryPoint.java")
    marker.parentFile.mkdirs()
    marker.writeText(
      """
      package hilt_aggregated_deps;

      import dagger.hilt.processor.internal.aggregateddeps.AggregatedDeps;

      @AggregatedDeps(
          components = {"dagger.hilt.components.SingletonComponent"},
          entryPoints = {"test.InitialEntryPoint"})
      public class _test_InitialEntryPoint {}
      """
        .trimIndent(),
    )
    compileAndAssertMerged(project, "test.InitialEntryPoint")
  }

  @Test
  fun unchangedMarkersKeepCompilationUpToDate() {
    val project = HiltMarkersProject().gradleProject
    compileAndAssertMerged(project, "test.InitialEntryPoint")

    val result = project.compileKotlin(task = ":compileKotlin")
    assertThat(result.task(":compileKotlin")?.outcome).isEqualTo(TaskOutcome.UP_TO_DATE)
    assertThat(result.task(":indexCompileKotlinHiltMarkers")).isNull()
  }

  @Test
  fun unrelatedUpstreamChangeDoesNotRecompileGraph() {
    val project = HiltMarkersProject().gradleProject
    project.rootDir
      .resolve("gradle.properties")
      .appendText("\nkotlin.build.report.output=file\norg.gradle.caching=false\n")
    val helper = project.libSource("test/Helper.kt")
    helper.writeText("package test\nclass Helper")
    compileAndAssertMerged(project, "test.InitialEntryPoint")

    val reports = project.rootDir.resolve("build/reports/kotlin-build")
    val previous = reports.listFiles().orEmpty().toSet()
    helper.writeText("package test\nclass Helper(val value: Int)")
    project.compileKotlin(task = ":compileKotlin")

    val report = reports.listFiles().orEmpty().single { it !in previous }
    assertThat(report.readText()).doesNotContain("Non-incremental compilation will be performed")
    assertThat(report.readText()).doesNotContain("IC_FAILED_TO_COMPILE_INCREMENTALLY")
    assertThat(compiledSourceNames(report, ":lib:compileKotlin")).contains("Helper.kt")
    assertThat(compiledSourceNames(report, ":compileKotlin")).doesNotContain("AppGraph.kt")
  }

  @Test
  fun inspectingCompileInputsBeforeProducerRunsDoesNotHideNewMarkers() {
    val project = HiltMarkersProject().gradleProject
    project.rootDir
      .resolve("build.gradle.kts")
      .appendText(
        """

        // A plugin may query task inputs while configuring the build.
        afterEvaluate {
          check(tasks.named("compileKotlin").get().inputs.properties.isNotEmpty())
        }
        """
          .trimIndent(),
      )
    val marker = project.libSource("hilt_aggregated_deps/_test_InitialEntryPoint.kt")
    val original = marker.readText()
    marker.delete()
    compileAndAssertMerged(project)

    marker.writeText(original)
    compileAndAssertMerged(project, "test.InitialEntryPoint")
  }

  @Test
  fun enablingHiltAfterEvaluationTracksNewMarkers() {
    val project = HiltMarkersProject(configureHiltLate = true).gradleProject
    val marker = project.libSource("hilt_aggregated_deps/_test_InitialEntryPoint.kt")
    val original = marker.readText()
    marker.delete()
    compileAndAssertMerged(project)

    marker.writeText(original)
    compileAndAssertMerged(project, "test.InitialEntryPoint")
  }

  @Test
  fun changingCustomComponentScopeUpdatesGraphWithUnchangedMarker() {
    val project = HiltMarkersProject().gradleProject
    project.rootDir
      .resolve("lib/build.gradle.kts")
      .appendText("\ndependencies { implementation(\"javax.inject:javax.inject:1\") }\n")
    project
      .libSource("dagger/hilt/DefineComponent.kt")
      .writeText("package dagger.hilt\nannotation class DefineComponent")
    val marker = project.libSource("hilt_aggregated_deps/_test_InitialEntryPoint.kt")
    marker.writeText(
      marker
        .readText()
        .replace("dagger.hilt.components.SingletonComponent", "test.FeatureComponent"),
    )

    val component = project.libSource("test/FeatureComponent.kt")
    val original =
      """
      package test

      @javax.inject.Scope annotation class FeatureScope

      @FeatureScope
      @dagger.hilt.DefineComponent
      interface FeatureComponent
      """
        .trimIndent()
    component.writeText(original)
    compileAndAssertMerged(project)

    component.writeText(original.replace("@FeatureScope", "@javax.inject.Singleton"))
    compileAndAssertMerged(project, "test.InitialEntryPoint")

    component.writeText(original)
    compileAndAssertMerged(project)
  }

  @Test
  fun restoringMarkerRestoresEntryPoint() {
    val project = HiltMarkersProject().gradleProject
    val marker = project.libSource("hilt_aggregated_deps/_test_InitialEntryPoint.kt")
    val original = marker.readText()
    compileAndAssertMerged(project, "test.InitialEntryPoint")

    marker.delete()
    compileAndAssertMerged(project)

    marker.writeText(original)
    compileAndAssertMerged(project, "test.InitialEntryPoint")
  }

  @Test
  fun addingMarkerPicksUpExistingEntryPoint() {
    val project = HiltMarkersProject().gradleProject
    project
      .libSource("test/OtherEntryPoint.kt")
      .writeText("package test\ninterface OtherEntryPoint")
    compileAndAssertMerged(project, "test.InitialEntryPoint")

    val original = project.libSource("hilt_aggregated_deps/_test_InitialEntryPoint.kt")
    project
      .libSource("hilt_aggregated_deps/_test_OtherEntryPoint.kt")
      .writeText(original.readText().replace("InitialEntryPoint", "OtherEntryPoint"))
    compileAndAssertMerged(project, "test.InitialEntryPoint", "test.OtherEntryPoint")
  }

  @Test
  fun movingMarkerToGraphComponentMakesEntryPointVisible() {
    val project = HiltMarkersProject().gradleProject
    val marker = project.libSource("hilt_aggregated_deps/_test_InitialEntryPoint.kt")
    val original = marker.readText()
    marker.writeText(original.replace("SingletonComponent", "ActivityComponent"))
    compileAndAssertMerged(project)

    marker.writeText(original)
    compileAndAssertMerged(project, "test.InitialEntryPoint")
  }

  @Test
  fun changingEntryPointOnExistingMarkerUpdatesGraph() {
    val project = HiltMarkersProject().gradleProject
    project
      .libSource("test/OtherEntryPoint.kt")
      .writeText("package test\ninterface OtherEntryPoint")
    compileAndAssertMerged(project, "test.InitialEntryPoint")

    val marker = project.libSource("hilt_aggregated_deps/_test_InitialEntryPoint.kt")
    marker.writeText(marker.readText().replace("test.InitialEntryPoint", "test.OtherEntryPoint"))
    compileAndAssertMerged(project, "test.OtherEntryPoint")
  }

  @Test
  fun removedMarkerIsDropped() {
    val project = HiltMarkersProject().gradleProject
    compileAndAssertMerged(project, "test.InitialEntryPoint")

    // The entry point stays. Only its marker goes away.
    project.libSource("hilt_aggregated_deps/_test_InitialEntryPoint.kt").delete()

    compileAndAssertMerged(project)
  }

  @Test
  fun removingMarkerUpdatesEveryGraphInTheScope() {
    val project = HiltMarkersProject().gradleProject
    val second = project.rootDir.resolve("src/main/kotlin/test/OtherGraph.kt")
    second.writeText(
      """
      package test

      import dev.zacsweers.metro.*
      import javax.inject.Singleton

      @OptIn(DelicateMetroApi::class, ExperimentalMetroApi::class)
      @MergeContributionsInIr
      @DependencyGraph(Singleton::class)
      interface OtherGraph

      fun hasEntryPoint(): Boolean = createGraph<OtherGraph>() is InitialEntryPoint
      """
        .trimIndent(),
    )

    fun otherGraphHasEntryPoint(): Boolean =
      project
        .classLoader(target = null)
        .loadClass("test.OtherGraphKt")
        .getMethod("hasEntryPoint")
        .invoke(null) as Boolean

    compileAndAssertMerged(project, "test.InitialEntryPoint")
    assertThat(otherGraphHasEntryPoint()).isTrue()

    project.libSource("hilt_aggregated_deps/_test_InitialEntryPoint.kt").delete()

    compileAndAssertMerged(project)
    assertThat(otherGraphHasEntryPoint()).isFalse()
  }

  private fun compileAndAssertMerged(project: GradleProject, vararg expected: String) {
    val result = project.compileKotlin(task = ":compileKotlin")
    val producer = result.task(":lib:compileKotlin")?.outcome
    val consumer = result.task(":compileKotlin")?.outcome
    assertWithMessage(
        "Producer compilation was %s and consumer compilation was %s",
        producer,
        consumer,
      )
      .that(project.mergedEntryPoints())
      .isEqualTo(expected.toList())
    assertThat(consumer).isEqualTo(TaskOutcome.SUCCESS)
  }

  private fun GradleProject.mergedEntryPoints() =
    classLoader(target = null)
      .loadClass("test.AppGraphKt")
      .getMethod("mergedEntryPoints")
      .invoke(null)

  private fun GradleProject.assertCompilationUpToDate() {
    val result = compileKotlin(task = ":compileKotlin")
    assertThat(result.task(":compileKotlin")?.outcome).isEqualTo(TaskOutcome.UP_TO_DATE)
  }

  private fun GradleProject.assertMatchesCleanBuild() {
    val incremental = mergedEntryPoints()
    compileKotlin(task = "clean", args = arrayOf(":compileKotlin", "--no-build-cache"))
    assertThat(mergedEntryPoints()).isEqualTo(incremental)
  }

  private fun GradleProject.addOtherEntryPoint() {
    libSource("test/OtherEntryPoint.kt").writeText("package test\ninterface OtherEntryPoint")
  }

  private fun GradleProject.addEntryPointMarker(name: String) =
    libSource("hilt_aggregated_deps/_test_${name.replace('.', '_')}.kt").apply {
      val template = libSource("hilt_aggregated_deps/_test_InitialEntryPoint.kt")
      writeText(
        template
          .readText()
          .replace("test.InitialEntryPoint", "test.$name")
          .replace("_test_InitialEntryPoint", nameWithoutExtension),
      )
    }

  private fun GradleProject.libSource(path: String) = rootDir.resolve("lib/src/main/kotlin/$path")

  private class HiltMarkersProject(private val configureHiltLate: Boolean = false) :
    MetroProject(
      multiplatform = false,
      reportsEnabled = false,
      // TestKit can start a build before macOS reports a script or source edit to Gradle's watcher.
      additionalGradleProperties = listOf("org.gradle.vfs.watch=false"),
    ) {
    private val script by lazy { gradleProject.rootDir.resolve("build.gradle.kts") }
    private val originalScript by lazy { script.readText() }

    fun configureHilt(body: String = "") {
      val optIn = "@file:OptIn(dev.zacsweers.metro.gradle.ExperimentalMetroGradleApi::class)"
      script.writeText(optIn + "\n" + originalScript.replace("includeHilt()", "hilt { $body }"))
    }

    override fun StringBuilder.onBuildScript() {
      val interop =
        if (configureHiltLate) {
          "includeDagger()"
        } else {
          "includeHilt()"
        }
      appendLine(
        """
        metro {
          if (path == ":") {
            interop { $interop }
          } else {
            enabled.set(false)
          }
        }
        """
          .trimIndent(),
      )

      if (configureHiltLate) {
        appendLine("""if (path == ":") { afterEvaluate { metro { interop { includeHilt() } } } }""")
      }
    }

    override fun buildGradleProject() = multiModuleProject {
      root {
        dependencies(Dependency.implementation(":lib"))
        sources(
          source(
            """
            @DependencyGraph(Singleton::class)
            interface AppGraph

            /** Returns the entry points that the graph implements. */
            fun mergedEntryPoints(): List<String> {
              val names = mutableSetOf<String>()
              fun visit(type: Class<*>) {
                if (!names.add(type.name)) return
                type.interfaces.forEach(::visit)
                type.superclass?.let(::visit)
              }
              visit(createGraph<AppGraph>().javaClass)
              return names.filter { it.endsWith("EntryPoint") }.sorted()
            }
            """,
            "AppGraph",
            extraImports = arrayOf("javax.inject.Singleton"),
          ),
        )
      }
      subproject("lib") {
        sources(
          source(
            """
            @Retention(AnnotationRetention.BINARY)
            annotation class AggregatedDeps(
              val components: Array<String>,
              val test: String = "",
              val replaces: Array<String> = [],
              val modules: Array<String> = [],
              val entryPoints: Array<String> = [],
            )
            """,
            fileNameWithoutExtension = "AggregatedDeps",
            packageName = "dagger.hilt.processor.internal.aggregateddeps",
            includeDefaultImports = false,
          ),
          source(
            "interface SingletonComponent",
            fileNameWithoutExtension = "SingletonComponent",
            packageName = "dagger.hilt.components",
            includeDefaultImports = false,
          ),
          source(
            "interface InitialEntryPoint",
            fileNameWithoutExtension = "InitialEntryPoint",
            includeDefaultImports = false,
          ),
          source(
            """
            @AggregatedDeps(
              components = ["dagger.hilt.components.SingletonComponent"],
              entryPoints = ["test.InitialEntryPoint"],
            )
            class _test_InitialEntryPoint
            """,
            fileNameWithoutExtension = "_test_InitialEntryPoint",
            packageName = "hilt_aggregated_deps",
            includeDefaultImports = false,
            extraImports = arrayOf("dagger.hilt.processor.internal.aggregateddeps.AggregatedDeps"),
          ),
        )
      }
    }
  }
}
