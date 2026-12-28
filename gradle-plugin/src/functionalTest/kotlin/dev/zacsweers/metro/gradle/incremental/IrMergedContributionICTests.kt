// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.gradle.incremental

import com.autonomousapps.kit.gradle.Dependency
import com.google.common.truth.Truth.assertThat
import dev.zacsweers.metro.gradle.KmpTarget
import dev.zacsweers.metro.gradle.MetroProject
import dev.zacsweers.metro.gradle.invokeMain
import org.junit.Test

class IrMergedContributionICTests :
  BaseIncrementalCompilationTest(KmpTarget.JVM, requiresMultiplatformIc = false) {

  @Test
  fun localAccessorChanges() {
    checkAccessorChanges(inherited = false, upstream = false)
  }

  @Test
  fun upstreamAccessorChanges() {
    checkAccessorChanges(inherited = false, upstream = true)
  }

  @Test
  fun inheritedLocalAccessorChanges() {
    checkAccessorChanges(inherited = true, upstream = false)
  }

  @Test
  fun inheritedUpstreamAccessorChanges() {
    checkAccessorChanges(inherited = true, upstream = true)
  }

  private fun checkAccessorChanges(inherited: Boolean, upstream: Boolean) {
    val owner =
      if (inherited) {
        "Parent"
      } else {
        "EntryPoint"
      }
    val fixture =
      object : MetroProject(multiplatform = false, reportsEnabled = false) {
        private val contributions = buildList {
          if (inherited) {
            add(source("interface Parent", owner))
            add(source("@ContributesTo(Unit::class) interface EntryPoint : Parent", "EntryPoint"))
          } else {
            add(source("@ContributesTo(Unit::class) interface EntryPoint", owner))
          }
        }

        override fun buildGradleProject() = multiModuleProject {
          root {
            sources(
              source(
                """
                @OptIn(ExperimentalMetroApi::class, DelicateMetroApi::class)
                @MergeContributionsInIr
                @DependencyGraph(Unit::class)
                interface Graph {
                  @Provides fun value(): String = "after"
                }
                """,
                "Graph",
              ),
              source(
                """
                fun main(): String {
                  val graph = createGraph<Graph>()
                  val getter = graph.javaClass.methods.firstOrNull { it.name == "getMessage" }
                  return getter?.invoke(graph) as? String ?: "before"
                }
                """,
                "Main",
              ),
            )
            if (upstream) {
              dependencies(Dependency.implementation(":lib"))
            } else {
              sources(*contributions.toTypedArray())
            }
          }
          if (upstream) {
            subproject("lib") { sources(contributions) }
          }
        }
      }

    val project = fixture.gradleProject
    val module =
      if (upstream) {
        project.rootDir.resolve("lib")
      } else {
        project.rootDir
      }
    val file = module.resolve("src/main/kotlin/test/$owner.kt")
    val original = file.readText()

    fun compileAndRead(): String {
      project.compileKotlin(task = ":compileKotlin")
      return project.invokeMain(target = null)
    }

    assertThat(compileAndRead()).isEqualTo("before")

    file.writeText("$original { val message: String }")
    assertThat(compileAndRead()).isEqualTo("after")

    file.writeText(original)
    assertThat(compileAndRead()).isEqualTo("before")
  }
}
