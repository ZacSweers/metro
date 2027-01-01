// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.gradle.incremental

import com.autonomousapps.kit.gradle.Dependency.Companion.implementation
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import dev.zacsweers.metro.gradle.KmpTarget
import dev.zacsweers.metro.gradle.KotlinToolingVersion
import dev.zacsweers.metro.gradle.MetroProject
import dev.zacsweers.metro.gradle.getTestCompilerToolingVersion
import dev.zacsweers.metro.gradle.invokeMain
import dev.zacsweers.metro.gradle.supportsTopLevelFirGen
import org.junit.Assume.assumeTrue
import org.junit.Test

class FunctionContributionICTests :
  BaseIncrementalCompilationTest(KmpTarget.JVM, requiresMultiplatformIc = false) {

  @Test
  fun functionEditsWithContributionProviders() {
    checkFunctionEdits(generateProviders = true)
  }

  @Test
  fun functionEditsWithoutContributionProviders() {
    checkFunctionEdits(generateProviders = false)
  }

  @Test
  fun privateEditsSkipGraphWithLocalFunctionMapContribution() {
    assumeTrue(KmpTarget.JVM in KmpTarget.selectedTargets())
    assumeTrue(getTestCompilerToolingVersion() >= KotlinToolingVersion("2.4.20-dev-6138"))

    val project =
      object :
          MetroProject(
            multiplatform = false,
            additionalGradleProperties =
              listOf(
                "kotlin.build.report.output=file",
                "org.gradle.caching=false",
                "org.gradle.vfs.watch=false",
                "metro.generateClassesInIr=true",
              ),
          ) {
          override fun StringBuilder.onBuildScript() {
            appendLine("@OptIn(dev.zacsweers.metro.gradle.DelicateMetroGradleApi::class)")
            appendLine("metro { enableTopLevelFunctionInjection.set(true) }")
          }

          override fun sources() =
            listOf(
              source("private fun helper() = 1", "Extra"),
              source(
                """
                @ContributesIntoMap(AppScope::class)
                @StringKey("first")
                internal fun message(input: Int): String = input.toString()
                """,
                "Message",
              ),
              source(
                """
                @DependencyGraph(AppScope::class)
                interface AppGraph {
                  @Provides val input: Int get() = 42
                  val messages: Map<String, String>
                }

                fun main(): Map<String, String> = createGraph<AppGraph>().messages
                """,
                "AppGraph",
              ),
            )
        }
        .gradleProject

    fun messages() = project.invokeMain<Map<String, String>>("test.AppGraphKt", target = null)

    project.compileKotlin(":compileKotlin")
    assertThat(messages()).containsExactly("first", "42")

    val sources = project.rootDir.resolve("src/main/kotlin/test")
    val extra = sources.resolve("Extra.kt")
    extra.writeText(extra.readText().replace("helper() = 1", "helper() = 2"))
    val report = project.compileIncrementally(":compileKotlin")
    val compiled = compiledSourceNames(report, ":compileKotlin")
    assertThat(compiled).contains("Extra.kt")
    assertThat(compiled).doesNotContain("AppGraph.kt")
    assertThat(messages()).containsExactly("first", "42")

    val message = sources.resolve("Message.kt")
    message.writeText(message.readText().replace("first", "second"))
    val rekeyed = project.compileIncrementally(":compileKotlin")
    assertThat(compiledSourceNames(rekeyed, ":compileKotlin")).contains("AppGraph.kt")
    assertThat(messages()).containsExactly("second", "42")
  }

  private fun checkFunctionEdits(generateProviders: Boolean) {
    assumeTrue(KmpTarget.JVM in KmpTarget.selectedTargets())
    assumeTrue(getTestCompilerToolingVersion().supportsTopLevelFirGen())

    val fixture =
      object :
        MetroProject(
          multiplatform = false,
          additionalGradleProperties =
            listOf(
              "kotlin.build.report.output=file",
              "org.gradle.caching=false",
              // On macOS a TestKit build can start before Gradle observes the previous edit.
              "org.gradle.vfs.watch=false",
            ),
        ) {
        override fun StringBuilder.onBuildScript() {
          appendLine(
            """
            @OptIn(dev.zacsweers.metro.gradle.DelicateMetroGradleApi::class)
            metro {
              if (project.path == ":lib") {
                enableTopLevelFunctionInjection.set(true)
                generateContributionProviders.set($generateProviders)
              }
            }
            """
              .trimIndent(),
          )
        }

        override fun buildGradleProject() = multiModuleProject {
          root {
            dependencies(implementation(":lib"))
            sources(
              source(
                """
                @DependencyGraph(AppScope::class)
                interface AppGraph {
                  val messages: Map<String, String>
                }
                """,
                "AppGraph",
              ),
              source(
                """
                @DependencyGraph(OtherScope::class)
                interface OtherGraph {
                  @Multibinds(allowEmpty = true) val messages: Map<String, String>
                  @Multibinds(allowEmpty = true) val texts: Map<String, CharSequence>
                }
                """,
                "OtherGraph",
              ),
              source(
                """
                fun main(): String {
                  val app = createGraph<AppGraph>()
                  val other = createGraph<OtherGraph>()
                  return listOf(app.messages, other.messages, other.texts)
                    .joinToString("|") { it.toSortedMap().toString() }
                }
                """,
                "Main",
              ),
            )
          }
          subproject("lib") {
            sources(
              source(
                """
                abstract class OtherScope

                @StringKey("base")
                @ContributesIntoMap(AppScope::class)
                fun baseline(): String = "stable"
                """,
                "Baseline",
              ),
            )
          }
        }

        val message =
          source(
            """
            @StringKey("first")
            @ContributesIntoMap(AppScope::class, binding<String>())
            fun message(): String = "one"
            """,
            "Message",
          )
      }

    val project = fixture.gradleProject
    val file = project.rootDir.resolve("lib/src/main/kotlin/test/Message.kt")
    val baseline = "{base=stable}|{}|{}"

    project.compileKotlin(":compileKotlin")
    assertThat(project.invokeMain<String>(target = null)).isEqualTo(baseline)

    fun edit(content: String?, expected: String, vararg graphs: String): Set<String> {
      if (content == null) {
        check(file.delete())
      } else {
        file.writeText(content)
      }

      val report = project.compileIncrementally(":compileKotlin")
      val producer = compiledSourceNames(report, ":lib:compileKotlin")
      if (content == null) {
        assertThat(producer).contains("Baseline.kt")
      } else {
        assertThat(producer).contains("Message.kt")
      }

      val consumer = compiledSourceNames(report, ":compileKotlin")
      for (graph in graphs) {
        assertThat(consumer).contains(graph)
      }

      val actual = project.invokeMain<String>(target = null)
      assertWithMessage("After editing Message.kt to %s", content).that(actual).isEqualTo(expected)
      return consumer
    }

    val added = fixture.message.source
    val renamed = added.replace("fun message", "fun renamed")
    val rekeyed = renamed.replace("first", "second")
    val moved = rekeyed.replace("AppScope", "OtherScope")
    val changed = moved.replace("one", "two")
    val rebound = changed.replace("binding<String>", "binding<CharSequence>")

    edit(added, "{base=stable, first=one}|{}|{}", "AppGraph.kt")
    edit(renamed, "{base=stable, first=one}|{}|{}", "AppGraph.kt")
    edit(rekeyed, "{base=stable, second=one}|{}|{}", "AppGraph.kt")
    edit(moved, "{base=stable}|{second=one}|{}", "AppGraph.kt", "OtherGraph.kt")
    val bodyEdit = edit(changed, "{base=stable}|{second=two}|{}")
    assertThat(bodyEdit).containsNoneOf("AppGraph.kt", "OtherGraph.kt")

    val reboundResult = "{base=stable}|{}|{second=two}"
    edit(rebound, reboundResult, "OtherGraph.kt")
    edit(null, baseline, "OtherGraph.kt")

    // Finish the incremental edits before comparing the changed binding with a clean build.
    file.writeText(rebound)
    project.compileKotlin(task = "clean", args = arrayOf(":compileKotlin", "--no-build-cache"))
    assertThat(project.invokeMain<String>(target = null)).isEqualTo(reboundResult)
  }
}
