// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.gradle.incremental

import com.autonomousapps.kit.gradle.Dependency
import com.google.common.truth.Truth.assertThat
import dev.zacsweers.metro.gradle.KmpTarget
import dev.zacsweers.metro.gradle.MetroProject
import dev.zacsweers.metro.gradle.invokeMain
import org.junit.Test

class BindingContainerMemberICTests :
  BaseIncrementalCompilationTest(KmpTarget.JVM, requiresMultiplatformIc = false) {

  @Test
  fun nestedFactoryInput() {
    checkBindingChange(nested = true)
  }

  @Test
  fun dynamicInput() {
    checkBindingChange(dynamic = true)
  }

  @Test
  fun nestedDynamicInput() {
    checkBindingChange(dynamic = true, nested = true)
  }

  @Test
  fun factoryInputAcrossModules() {
    checkBindingChange(acrossModules = true)
  }

  @Test
  fun nestedFactoryInputAcrossModules() {
    checkBindingChange(acrossModules = true, nested = true)
  }

  @Test
  fun dynamicInputAcrossModules() {
    checkBindingChange(acrossModules = true, dynamic = true)
  }

  @Test
  fun nestedDynamicInputAcrossModules() {
    checkBindingChange(acrossModules = true, dynamic = true, nested = true)
  }

  private fun checkBindingChange(
    acrossModules: Boolean = false,
    dynamic: Boolean = false,
    nested: Boolean = false,
  ) {
    val input =
      if (nested) {
        "Outer"
      } else {
        "Leaf"
      }
    val factory =
      if (dynamic) {
        ""
      } else {
        """
        @DependencyGraph.Factory interface Factory {
          fun create(@Includes input: $input): AppGraph
        }
        """
      }
    val create =
      if (dynamic) {
        "createDynamicGraph<AppGraph>($input())"
      } else {
        "createGraphFactory<AppGraph.Factory>().create($input())"
      }

    val fixture =
      object :
        MetroProject(
          multiplatform = false,
          additionalGradleProperties = listOf("org.gradle.caching=false"),
        ) {
        private val leaf =
          source(
            """
            @BindingContainer class Leaf {
              fun Int.extra(): Int = this
            }
            """,
            "Leaf",
          )

        private fun ProjectModuleBuilder.containers() {
          sources(leaf)
          if (nested) {
            sources(source("@BindingContainer(includes = [Leaf::class]) class Outer", "Outer"))
          }
        }

        private val graph =
          source(
            """
            @DependencyGraph interface AppGraph {
              @Provides fun two(): Int = 2
              @Provides @IntoSet fun one(): Int = 1
              val numbers: Set<Int>
              $factory
            }
            """,
            "AppGraph",
          )
        private val main = source("fun main(): Set<Int> = $create.numbers", "Main")

        override fun buildGradleProject() = multiModuleProject {
          root {
            sources(graph, main)
            if (acrossModules) {
              dependencies(Dependency.implementation(":lib"))
            } else {
              containers()
            }
          }
          if (acrossModules) {
            subproject("lib") { containers() }
          }
        }
      }

    val project = fixture.gradleProject
    fun numbers(): Set<Int> {
      project.compileKotlin(task = ":compileKotlin")
      return project.invokeMain(target = null)
    }

    assertThat(numbers()).containsExactly(1)

    val producer =
      if (acrossModules) {
        project.rootDir.resolve("lib")
      } else {
        project.rootDir
      }
    val file = producer.resolve("src/main/kotlin/test/Leaf.kt")
    val original = file.readText()
    file.writeText(original.replace("fun Int.extra", "@Binds @IntoSet fun Int.extra"))
    assertThat(numbers()).containsExactly(1, 2)

    file.writeText(original)
    assertThat(numbers()).containsExactly(1)
  }
}
