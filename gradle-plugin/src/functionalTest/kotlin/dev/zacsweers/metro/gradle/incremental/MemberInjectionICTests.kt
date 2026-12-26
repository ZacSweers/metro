// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.gradle.incremental

import com.autonomousapps.kit.gradle.Dependency
import com.google.common.truth.Truth.assertThat
import dev.zacsweers.metro.gradle.KmpTarget
import dev.zacsweers.metro.gradle.KotlinToolingVersion
import dev.zacsweers.metro.gradle.MetroProject
import dev.zacsweers.metro.gradle.getTestCompilerToolingVersion
import dev.zacsweers.metro.gradle.invokeMain
import org.junit.Assume.assumeTrue
import org.junit.Test

class MemberInjectionICTests :
  BaseIncrementalCompilationTest(KmpTarget.JVM, requiresMultiplatformIc = false) {

  @Test
  fun changedInjectedMethodParameterTypeRecompilesConsumer() {
    checkParameterChange(
      providers =
        """
        @Provides fun text(): String = "original"
        @Provides fun number(): Int = 42
      """,
      before = "input: String",
      after = "input: Int",
      expected = "42",
    )
  }

  @Test
  fun changedInjectedMethodParameterQualifierRecompilesConsumer() {
    // Before Kotlin 2.4.0, the classpath snapshot misses annotation argument changes.
    assumeTrue(getTestCompilerToolingVersion() >= KotlinToolingVersion("2.4.0"))

    checkParameterChange(
      providers =
        """
        @Provides @Named("first") fun first(): String = "original"
        @Provides @Named("second") fun second(): String = "updated"
      """,
      before = """@Named("first") input: String""",
      after = """@Named("second") input: String""",
      expected = "updated",
    )
  }

  private fun checkParameterChange(
    providers: String,
    before: String,
    after: String,
    expected: String,
  ) {
    fun targetSource(parameter: String) =
      """
      @Inject class Target {
        lateinit var value: String
          private set

        @Inject fun receive($parameter) {
          value = input.toString()
        }
      }
    """

    val fixture =
      object :
        MetroProject(
          multiplatform = false,
          additionalGradleProperties =
            listOf("kotlin.build.report.output=file", "org.gradle.caching=false"),
        ) {
        val targetClass = source(targetSource(before))

        override fun buildGradleProject() = multiModuleProject {
          root {
            dependencies(Dependency.implementation(":lib"))
            sources(
              source(
                """
                @DependencyGraph interface AppGraph {
                  val target: Target
                  $providers
                }

                fun main(): String = createGraph<AppGraph>().target.value
                """,
                "AppGraph",
              ),
            )
          }
          subproject("lib") { sources(targetClass) }
        }
      }
    val project = fixture.gradleProject
    project.compileKotlin(task = ":compileKotlin")
    assertThat(project.invokeMain<String>(className = "test.AppGraphKt", target = null))
      .isEqualTo("original")

    project.subprojects
      .single()
      .modify(
        project.rootDir,
        fixture.targetClass,
        targetSource(after),
        sourceSet = "main",
      )
    val reports = project.rootDir.resolve("build/reports/kotlin-build")
    val previous = reports.listFiles().orEmpty().toSet()
    project.compileKotlin(task = ":compileKotlin")
    assertThat(project.invokeMain<String>(className = "test.AppGraphKt", target = null))
      .isEqualTo(expected)

    val report = reports.listFiles().orEmpty().single { it !in previous }
    assertThat(compiledSourceNames(report, ":compileKotlin")).contains("AppGraph.kt")
    assertThat(report.readText()).doesNotContain("Non-incremental compilation will be performed")
    assertThat(report.readText()).doesNotContain("IC_FAILED_TO_COMPILE_INCREMENTALLY")
  }
}
