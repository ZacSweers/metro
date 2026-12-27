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

class OptionalBindingICTests :
  BaseIncrementalCompilationTest(KmpTarget.JVM, requiresMultiplatformIc = false) {

  @Test
  fun changingOptionalBindingTypeRecompilesConsumer() {
    checkOptionalBindingChange("""@Named("x") fun optional(): Int""")
  }

  @Test
  fun changingOptionalBindingQualifierRecompilesConsumer() {
    // Before Kotlin 2.4.0, the classpath snapshot misses annotation argument changes.
    assumeTrue(getTestCompilerToolingVersion() >= KotlinToolingVersion("2.4.0"))

    checkOptionalBindingChange("""@Named("y") fun optional(): Long""")
  }

  private fun checkOptionalBindingChange(after: String) {
    fun module(method: String) =
      """
      @dagger.Module interface ExternalBindings {
        @dagger.BindsOptionalOf $method
      }
      """

    val original = module("""@Named("x") fun optional(): Long""")
    val fixture =
      object : MetroProject(multiplatform = false) {
        val bindings = source(original)

        override fun StringBuilder.onBuildScript() {
          appendLine("metro { interop { includeDagger() } }")
        }

        override fun buildGradleProject() = multiModuleProject {
          root {
            dependencies(Dependency.implementation(":lib"))
            sources(
              source(
                """
                @DependencyGraph(bindingContainers = [ExternalBindings::class])
                interface AppGraph {
                  @Named("x") val value: java.util.Optional<Long>
                }

                fun main() = createGraph<AppGraph>().value.isPresent
                """,
              ),
            )
          }
          subproject("lib") { sources(bindings) }
        }
      }
    val project = fixture.gradleProject
    val lib = project.subprojects.single()

    fun checkGraph() {
      project.compileKotlin(task = ":compileKotlin")
      assertThat(project.invokeMain<Boolean>("test.AppGraphKt", target = null)).isFalse()
    }

    checkGraph()
    lib.modify(project.rootDir, fixture.bindings, module(after), sourceSet = "main")

    val result = project.compileKotlinAndFail(task = ":compileKotlin")
    assertThat(result.output)
      .contains("""[Metro/MissingBinding] No binding found for @Named("x") Optional<Long>""")
    assertThat(result.output).doesNotContain("IC_FAILED_TO_COMPILE_INCREMENTALLY")

    lib.modify(project.rootDir, fixture.bindings, original, sourceSet = "main")
    checkGraph()
  }
}
