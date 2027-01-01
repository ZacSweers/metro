// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.gradle.incremental

import com.autonomousapps.kit.gradle.Dependency.Companion.implementation
import com.google.common.truth.Truth.assertThat
import dev.zacsweers.metro.gradle.KmpTarget
import dev.zacsweers.metro.gradle.MetroProject
import dev.zacsweers.metro.gradle.source as testSource
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

@RunWith(Parameterized::class)
class FunctionContributionKlibICTests(target: KmpTarget) : BaseIncrementalCompilationTest(target) {

  companion object {
    @JvmStatic
    @Parameterized.Parameters(name = "{0}")
    fun targets(): List<KmpTarget> = KmpTarget.selectedTargets()
  }

  @Test
  fun deletingContributedFunctionRemovesOnlyItsMapEntry() {
    assumeTrue(target == KmpTarget.JS || target == KmpTarget.WASM_JS)

    val platform = "${target.gradleTargetName}Main"
    val fixture =
      object :
        MetroProject(
          additionalGradleProperties =
            listOf("kotlin.build.report.output=file", "org.gradle.caching=false"),
        ) {
        override fun multiplatformTargetsBlock(): String =
          "kotlin { ${target.gradleTargetName} { nodejs(); binaries.executable() } }\n"

        override fun StringBuilder.onBuildScript() {
          appendLine(
            """
            @OptIn(dev.zacsweers.metro.gradle.DelicateMetroGradleApi::class)
            metro { enableTopLevelFunctionInjection.set(project.path == ":lib") }
            """
              .trimIndent(),
          )
        }

        override fun buildGradleProject() = multiModuleProject {
          root {
            dependencies(implementation(":lib"))
            sources(
              testSource(
                """
                @DependencyGraph(AppScope::class)
                interface AppGraph {
                  val messages: Map<String, String>
                }

                fun main() {
                  println("messages=" + createGraph<AppGraph>().messages.keys.sorted())
                }
                """,
                "AppGraph",
                sourceSet = platform,
              ),
            )
          }
          subproject("lib") {
            sources(
              testSource(
                """
                @StringKey("base")
                @ContributesIntoMap(AppScope::class)
                fun baseline(): String = "stable"
                """,
                "Baseline",
                sourceSet = platform,
              ),
              testSource(
                """
                @StringKey("extra")
                @ContributesIntoMap(AppScope::class)
                fun extra(): String = "new"
                """,
                "Extra",
                sourceSet = platform,
              ),
            )
          }
        }
      }

    val project = fixture.gradleProject
    val run = ":${target.gradleTargetName}NodeDevelopmentRun"
    assertThat(project.compileKotlin(run).output).contains("messages=[base, extra]")

    check(project.rootDir.resolve("lib/src/$platform/kotlin/test/Extra.kt").delete())
    val report = project.compileIncrementally()
    assertThat(compiledSourceNames(report, compileTaskFor("lib"))).contains("Baseline.kt")
    assertThat(compiledSourceNames(report, compileTaskFor())).contains("AppGraph.kt")
    assertThat(project.compileKotlin(run).output).contains("messages=[base]")
    val clean = project.compileKotlin("clean", args = arrayOf(run))
    assertThat(clean.output).contains("messages=[base]")
  }
}
