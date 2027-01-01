// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.gradle.incremental

import com.autonomousapps.kit.gradle.Dependency.Companion.implementation
import com.google.common.truth.Truth.assertThat
import dev.zacsweers.metro.gradle.KmpTarget
import dev.zacsweers.metro.gradle.KotlinToolingVersion
import dev.zacsweers.metro.gradle.MetroProject
import dev.zacsweers.metro.gradle.getTestCompilerToolingVersion
import dev.zacsweers.metro.gradle.invokeMain
import dev.zacsweers.metro.gradle.source as testSource
import dev.zacsweers.metro.gradle.supportsTopLevelFirGen
import dev.zacsweers.metro.gradle.toKotlinVersion
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

@RunWith(Parameterized::class)
class LocalContributionICTests(target: KmpTarget) : BaseIncrementalCompilationTest(target) {
  companion object {
    @JvmStatic
    @Parameterized.Parameters(name = "{0}")
    fun targets(): List<KmpTarget> = KmpTarget.selectedTargets()
  }

  @Test
  fun localContributionsWithoutHintsStayInTheirModule() {
    assumeTrue(target == KmpTarget.JVM)
    assumeTrue(getTestCompilerToolingVersion().supportsTopLevelFirGen())

    val fixture =
      object :
        MetroProject(
          multiplatform = false,
          additionalGradleProperties =
            listOf("kotlin.build.report.output=file", "org.gradle.caching=false"),
        ) {
        override fun StringBuilder.onBuildScript() {
          appendLine("metro { generateContributionHints.set(false) }")
        }

        override fun buildGradleProject() = multiModuleProject {
          root {
            dependencies(implementation(":lib"))
            sources(
              source(
                """
                @DependencyGraph(AppScope::class)
                interface Consumer {
                  @Multibinds(allowEmpty = true) val parts: Set<Part>
                }

                fun main(): Int = createGraph<Consumer>().parts.size
                """,
                "Consumer",
              ),
            )
          }

          subproject("lib") { sources(source("interface Part", "Part")) }
        }

        val part = source("@ContributesIntoSet(AppScope::class) class Added : Part")
      }

    val project = fixture.gradleProject
    project.compileKotlin(":compileKotlin")

    val file = project.rootDir.resolve("lib/src/main/kotlin/test/Added.kt")
    file.writeText(fixture.part.source)
    val report = project.compileIncrementally(":compileKotlin")
    assertThat(compiledSourceNames(report, ":lib:compileKotlin")).contains("Added.kt")
    assertThat(compiledSourceNames(report, ":compileKotlin")).doesNotContain("Consumer.kt")

    project.compileKotlin("clean", args = arrayOf(":compileKotlin"))
    assertThat(project.invokeMain<Int>("test.ConsumerKt", target = null)).isEqualTo(0)
  }

  @Test
  fun localContributionsWithoutHintsFollowScopeChanges() {
    assumeTrue(target != KmpTarget.NATIVE_HOST)
    checkScopeChanges(generateHints = false)
  }

  @Test
  fun movingContributionBetweenScopesWithFirHints() {
    assumeTrue(target == KmpTarget.JS || target == KmpTarget.WASM_JS)
    // Earlier compilers can leave a removed hint in the KLIB or fall back to a clean build.
    // https://youtrack.jetbrains.com/issue/KT-89912
    assumeTrue(getTestCompilerToolingVersion() >= KotlinToolingVersion("2.5.0-Beta2"))
    checkScopeChanges(generateHints = true)
  }

  private fun checkScopeChanges(generateHints: Boolean) {
    assumeTrue(getTestCompilerToolingVersion().supportsTopLevelFirGen())

    val sourceSet = "${target.gradleTargetName}Main"
    val web = target == KmpTarget.JS || target == KmpTarget.WASM_JS
    val needsGraphLookup =
      web && getTestCompilerToolingVersion().toKotlinVersion() == KotlinVersion(2, 4, 20)
    fun platform(source: String, name: String) = testSource(source, name, sourceSet = sourceSet)

    val fixture =
      object :
        MetroProject(
          additionalGradleProperties =
            listOf(
              "kotlin.build.report.output=file",
              "org.gradle.caching=false",
              "org.gradle.vfs.watch=false",
            ),
        ) {
        override fun StringBuilder.onBuildScript() {
          appendLine("metro { generateContributionHints.set($generateHints) }")
        }

        override fun sources() =
          listOf(
            platform(
              """
              @DependencyGraph(AppScope::class)
              interface AppGraph {
                @Multibinds(allowEmpty = true) val parts: Set<Part>
              }

              fun main(): Boolean = createGraph<AppGraph>().parts.isNotEmpty()
              """,
              "AppGraph",
            ),
            platform("interface Part", "Part"),
            platform(
              """
              @DependencyGraph(Unit::class)
              interface OtherGraph {
                @Multibinds(allowEmpty = true) val parts: Set<Part>
              }
              """,
              "OtherGraph",
            ),
            platform("@DependencyGraph interface Unscoped", "Unscoped"),
            platform("private fun unrelated() = 1", "Unrelated"),
          )

        val part = platform("@ContributesIntoSet(AppScope::class) class Added : Part", "Added")
      }

    val project = fixture.gradleProject
    fun assertContribution(graph: String, present: Boolean) {
      val report = project.asMetroProject.mainReports.forGraph("test/$graph")
      assertThat(report.dumpKotlinLike.contains("Added")).isEqualTo(present)
      if (graph == "AppGraph") {
        ifJvmTarget {
          assertThat(project.invokeMain<Boolean>("test.AppGraphKt")).isEqualTo(present)
        }
      }
    }

    project.compileKotlin()
    assertContribution("AppGraph", present = false)
    assertContribution("OtherGraph", present = false)

    val sources = project.rootDir.resolve("src/$sourceSet/kotlin/test")
    fun recompile(): Set<String> {
      val report = project.compileIncrementally()
      return compiledSourceNames(report, compileTaskFor())
    }

    fun expectRecompiled(vararg files: String) {
      val compiled = recompile()
      if (needsGraphLookup) {
        assertThat(compiled).containsAtLeastElementsIn(files)
        assertThat(compiled).containsNoneOf("Part.kt", "Unrelated.kt")
      } else {
        assertThat(compiled).containsExactlyElementsIn(files)
      }
    }

    val part = sources.resolve("Added.kt")
    part.writeText(fixture.part.source)
    expectRecompiled("Added.kt", "AppGraph.kt")
    assertContribution("AppGraph", present = true)

    sources.resolve("Unrelated.kt").writeText("package test\nprivate fun unrelated() = 2\n")
    val unrelated = recompile()
    assertThat(unrelated).contains("Unrelated.kt")
    if (needsGraphLookup) {
      assertThat(unrelated).doesNotContain("Part.kt")
    } else {
      assertThat(unrelated).containsNoneOf("AppGraph.kt", "OtherGraph.kt", "Unscoped.kt")
    }

    part.writeText(fixture.part.source.replace("AppScope::class", "Unit::class"))
    expectRecompiled("Added.kt", "AppGraph.kt", "OtherGraph.kt")
    assertContribution("AppGraph", present = false)
    assertContribution("OtherGraph", present = true)

    check(part.delete())
    expectRecompiled("OtherGraph.kt")
    assertContribution("OtherGraph", present = false)
  }
}
