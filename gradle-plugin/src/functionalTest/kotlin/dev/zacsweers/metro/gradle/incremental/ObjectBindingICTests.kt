// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.gradle.incremental

import com.autonomousapps.kit.gradle.Dependency
import com.google.common.truth.Truth.assertThat
import dev.zacsweers.metro.gradle.KmpTarget
import dev.zacsweers.metro.gradle.MetroProject
import dev.zacsweers.metro.gradle.invokeMain
import org.junit.Test

class ObjectBindingICTests :
  BaseIncrementalCompilationTest(KmpTarget.JVM, requiresMultiplatformIc = false) {

  @Test
  fun changingTransitiveObjectToClassRemovesBinding() {
    checkObjectBinding(acrossModules = false)
  }

  @Test
  fun changingTransitiveObjectToClassRemovesBindingAcrossModules() {
    checkObjectBinding(acrossModules = true)
  }

  private fun checkObjectBinding(acrossModules: Boolean) {
    val fixture =
      object : MetroProject(multiplatform = false) {
        private val service = source("object Service")
        private val consumer = source("@Inject class Consumer(val service: Service)")

        override fun buildGradleProject() = multiModuleProject {
          root {
            // Keep Service out of the graph source so Kotlin doesn't record a direct reference.
            sources(
              source("@DependencyGraph interface AppGraph { val consumer: Consumer }"),
              source(
                "fun main() = createGraph<AppGraph>().consumer.service.javaClass.simpleName",
                "Main",
              ),
            )
            if (acrossModules) {
              dependencies(Dependency.implementation(":lib"))
            } else {
              sources(service, consumer)
            }
          }
          if (acrossModules) {
            subproject("lib") { sources(service, consumer) }
          }
        }
      }
    val project = fixture.gradleProject
    fun checkGraph() {
      project.compileKotlin(task = ":compileKotlin")
      assertThat(project.invokeMain<String>(target = null)).isEqualTo("Service")
    }

    checkGraph()

    val producer =
      if (acrossModules) {
        project.rootDir.resolve("lib")
      } else {
        project.rootDir
      }
    val file = producer.resolve("src/main/kotlin/test/Service.kt")
    val original = file.readText()
    file.writeText(original.replace("object Service", "class Service"))

    val result = project.compileKotlinAndFail(task = ":compileKotlin")
    assertThat(result.output).contains("[Metro/MissingBinding] No binding found for Service")
    assertThat(result.output).doesNotContain("IC_FAILED_TO_COMPILE_INCREMENTALLY")

    file.writeText(original)
    checkGraph()
  }
}
