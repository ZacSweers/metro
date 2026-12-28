// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.gradle.incremental

import com.autonomousapps.kit.GradleProject
import com.autonomousapps.kit.gradle.Dependency
import com.google.common.truth.Truth.assertThat
import dev.zacsweers.metro.gradle.KmpTarget
import dev.zacsweers.metro.gradle.MetroProject
import dev.zacsweers.metro.gradle.classLoader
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
    assertThat(result.task(":compileKotlin")?.outcome).isEqualTo(TaskOutcome.SUCCESS)

    val merged =
      project
        .classLoader(target = null)
        .loadClass("test.AppGraphKt")
        .getMethod("mergedEntryPoints")
        .invoke(null)
    assertThat(merged).isEqualTo(expected.toList())
  }

  private fun GradleProject.libSource(path: String) = rootDir.resolve("lib/src/main/kotlin/$path")

  private class HiltMarkersProject(private val configureHiltLate: Boolean = false) :
    MetroProject(multiplatform = false, reportsEnabled = false) {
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
