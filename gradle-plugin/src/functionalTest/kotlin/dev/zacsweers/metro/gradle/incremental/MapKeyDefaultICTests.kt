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
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

@RunWith(Parameterized::class)
class MapKeyDefaultICTests(target: KmpTarget) : BaseIncrementalCompilationTest(target) {

  companion object {
    @JvmStatic
    @Parameterized.Parameters(name = "{0}")
    fun targets(): List<KmpTarget> = KmpTarget.selectedTargets()
  }

  @Test
  fun changingMapKeyDefaultInDependencyRecompilesGraph() {
    assumeTrue(target != KmpTarget.NATIVE_HOST)
    assumeTrue(getTestCompilerToolingVersion() >= KotlinToolingVersion("2.4.20-dev-6138"))

    val platform = "${target.gradleTargetName}Main"
    val fixture =
      object :
        MetroProject(
          additionalGradleProperties =
            listOf(
              "kotlin.build.report.output=file",
              "org.gradle.caching=false",
              "metro.generateClassesInIr=true",
            ),
        ) {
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

                fun main(): String = createGraph<AppGraph>().messages.keys.single()
                """,
                "AppGraph",
                sourceSet = platform,
              ),
              testSource(
                """
                @DependencyGraph(Unit::class)
                interface ExplicitGraph {
                  val messages: Map<String, String>
                }
                """,
                "ExplicitGraph",
                sourceSet = platform,
              ),
            )
          }
          subproject("lib") {
            sources(
              testSource(
                """
                @MapKey
                @Target(AnnotationTarget.FUNCTION)
                annotation class MessageKey(val value: String = "first")
                """,
                "MessageKey",
                sourceSet = platform,
              ),
              testSource(
                """
                @BindingContainer
                @ContributesTo(AppScope::class)
                object Messages {
                  @Provides @IntoMap @MessageKey
                  fun message(): String = "hello"
                }
                """,
                "Messages",
                sourceSet = platform,
              ),
              testSource(
                """
                @BindingContainer
                @ContributesTo(Unit::class)
                object ExplicitMessages {
                  @Provides @IntoMap @MessageKey("fixed")
                  fun message(): String = "hello"
                }
                """,
                "ExplicitMessages",
                sourceSet = platform,
              ),
            )
          }
        }
      }

    val project = fixture.gradleProject
    fun assertKey(expected: String) {
      val graph = project.asMetroProject.mainReports.forGraph("test/AppGraph")
      assertThat(graph.dumpKotlinLike).contains("\"$expected\"")
      ifJvmTarget { assertThat(project.invokeMain<String>("test.AppGraphKt")).isEqualTo(expected) }
    }

    project.compileKotlin()
    assertKey("first")

    val key = project.rootDir.resolve("lib/src/$platform/kotlin/test/MessageKey.kt")
    key.writeText(key.readText().replace("first", "second"))
    val report = project.compileIncrementally()
    assertThat(compiledSourceNames(report, compileTaskFor("lib"))).contains("MessageKey.kt")
    assertThat(compiledSourceNames(report, compileTaskFor())).containsExactly("AppGraph.kt")
    assertKey("second")
  }
}
