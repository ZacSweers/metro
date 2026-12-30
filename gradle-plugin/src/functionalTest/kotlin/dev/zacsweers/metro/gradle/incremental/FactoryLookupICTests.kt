// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.gradle.incremental

import com.autonomousapps.kit.GradleProject
import com.autonomousapps.kit.gradle.Dependency
import com.google.common.truth.Truth.assertThat
import dev.zacsweers.metro.gradle.KmpTarget
import dev.zacsweers.metro.gradle.KotlinToolingVersion
import dev.zacsweers.metro.gradle.MetroProject
import dev.zacsweers.metro.gradle.getTestCompilerToolingVersion
import dev.zacsweers.metro.gradle.getTestOmitRedundantMirrorsOverride
import dev.zacsweers.metro.gradle.invokeMain
import dev.zacsweers.metro.gradle.source as testSource
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test

class FactoryLookupICTests :
  BaseIncrementalCompilationTest(KmpTarget.JVM, requiresMultiplatformIc = false) {

  @Before
  fun requireIrFactories() {
    assumeTrue(getTestCompilerToolingVersion() >= KotlinToolingVersion("2.4.20-dev-6138"))
    assumeTrue(getTestOmitRedundantMirrorsOverride() != false)
  }

  @Test
  fun privateEditsSkipGraphBeforeAndAfterRecompilingIt() {
    val project = compileProject()
    val leaf = project.localLeaf
    leaf.writeText(leaf.readText().replace("helper() = 1", "helper() = 2"))
    assertThat(project.recompile()).containsExactly("Leaf.kt")

    project.recompileGraph()
    leaf.writeText(leaf.readText().replace("helper() = 2", "helper() = 3"))
    assertThat(project.recompile()).containsExactly("Leaf.kt")
  }

  @Test
  fun graphDistinguishesPreviousOutputFromDependencyWithSameModuleName() {
    val project = compileProject()
    project.recompileGraph()

    val lookups = project.asMetroProject.reports("main").lookups
    assertThat(lookups).contains("test.Leaf.MetroFactory,CLASSIFIER,invoke")
    assertThat(lookups).doesNotContain("test.Leaf,PACKAGE,MetroFactory")
    assertThat(lookups).contains("test.Other,PACKAGE,MetroFactory")
  }

  @Test
  fun movingClassToDependencyAndBackUpdatesFactoryLookup() {
    val project = compileProject()
    project.moveLeafToDependency()
    assertThat(project.asMetroProject.reports("main").lookups)
      .contains("test.Leaf,PACKAGE,MetroFactory")

    check(project.externalLeaf.renameTo(project.localLeaf))
    assertThat(project.recompile()).contains("AppGraph.kt")
    project.recompileGraph()
    project.localLeaf.appendText("\nprivate fun unrelated() = Unit\n")
    assertThat(project.recompile()).containsExactly("Leaf.kt")
  }

  @Test
  fun removingInjectionAfterMovingClassInvalidatesGraph() {
    val project = compileProject()
    project.recompileGraph()
    project.moveLeafToDependency()

    val external = project.externalLeaf
    external.writeText(external.readText().replace("@Inject class Leaf", "class Leaf"))
    val result = project.compileKotlinAndFail(task = ":compileKotlin")
    assertThat(result.output).doesNotContain("Incremental compilation failed")
    assertThat(result.output).contains("[Metro/MissingBinding] No binding found for Leaf")
  }

  @Test
  fun firstInjectedMethodInvalidatesGraphEvenWhenConstructorIsUnchanged() {
    val project = compileProject()
    project.recompileGraph()
    assertThat(project.invokeMain<String>("test.AppGraphKt", target = null)).isEqualTo("before")

    val leaf = project.localLeaf
    leaf.writeText(leaf.readText().replace("fun update()", "@Inject fun update()"))
    assertThat(project.recompile()).contains("AppGraph.kt")
    assertThat(project.invokeMain<String>("test.AppGraphKt", target = null)).isEqualTo("after")
  }

  @Test
  fun friendOutputKeepsFactoryClassLookup() {
    val project =
      object : MetroProject(multiplatform = false) {
          override fun sources() =
            listOf(
              source("@Inject internal class Token"),
              testSource(
                "@DependencyGraph internal interface TestGraph { val token: Token }",
                sourceSet = "test",
              ),
            )
        }
        .gradleProject

    project.compileKotlin(task = ":compileTestKotlin")
    assertThat(project.asMetroProject.reports("test").lookups)
      .contains("test.Token,PACKAGE,MetroFactory")
  }

  private fun compileProject(): GradleProject {
    val project =
      object :
          MetroProject(
            multiplatform = false,
            additionalGradleProperties =
              listOf("kotlin.build.report.output=file", "org.gradle.caching=false"),
          ) {
          override fun StringBuilder.onBuildScript() {
            appendLine("""kotlin { compilerOptions { moduleName.set("same") } }""")
          }

          override fun buildGradleProject() = multiModuleProject {
            root {
              dependencies(Dependency.implementation(":lib"))
              sources(
                source(
                  """
                @Inject class Leaf {
                  var value = "before"
                  fun update() { value = "after" }
                }
                private fun helper() = 1
                """,
                ),
                // Keep Leaf out of the graph source so only Metro records its lookup there.
                source(
                  "@Inject class Root(leaf: Leaf, val other: Other) { val value = leaf.value }",
                ),
                source(
                  """
                @DependencyGraph interface AppGraph { val root: Root }

                fun main(): String = createGraph<AppGraph>().root.value
                """,
                ),
              )
            }
            subproject("lib") { sources(source("@Inject class Other")) }
          }
        }
        .gradleProject
    project.compileKotlin(task = ":compileKotlin")
    return project
  }

  private val GradleProject.localLeaf
    get() = rootDir.resolve("src/main/kotlin/test/Leaf.kt")

  private val GradleProject.externalLeaf
    get() = rootDir.resolve("lib/src/main/kotlin/test/Leaf.kt")

  private fun GradleProject.moveLeafToDependency() {
    check(localLeaf.renameTo(externalLeaf))
    assertThat(recompile()).contains("AppGraph.kt")
  }

  private fun GradleProject.recompileGraph() {
    rootDir
      .resolve("src/main/kotlin/test/AppGraph.kt")
      .appendText("\nprivate fun refresh() = Unit\n")
    assertThat(recompile()).containsExactly("AppGraph.kt")
  }

  private fun GradleProject.recompile(): Set<String> {
    val reports = rootDir.resolve("build/reports/kotlin-build")
    val previous = reports.listFiles().orEmpty().toSet()
    val result = compileKotlin(task = ":compileKotlin")

    // Gradle can retry a failed incremental compile and still report success.
    assertThat(result.output).doesNotContain("Incremental compilation failed")
    val report = reports.listFiles().orEmpty().single { it !in previous }
    assertThat(report.readText()).doesNotContain("IC_FAILED_TO_COMPILE_INCREMENTALLY")
    return compiledSourceNames(report, ":compileKotlin")
  }
}
