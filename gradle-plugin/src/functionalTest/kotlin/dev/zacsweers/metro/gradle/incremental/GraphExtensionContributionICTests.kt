// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.gradle.incremental

import com.google.common.truth.Truth.assertThat
import dev.zacsweers.metro.gradle.KmpTarget
import dev.zacsweers.metro.gradle.MetroProject
import dev.zacsweers.metro.gradle.invokeMain
import org.junit.Test

class GraphExtensionContributionICTests :
  BaseIncrementalCompilationTest(KmpTarget.JVM, requiresMultiplatformIc = false) {

  @Test
  fun addingInheritedContributedAccessorRegeneratesChild() {
    val fixture =
      object :
        MetroProject(
          multiplatform = false,
          additionalGradleProperties =
            listOf("metro.generateClassesInIr=false", "org.gradle.caching=false"),
        ) {
        override fun sources() =
          listOf(
            source("interface Parent"),
            source("@ContributesTo(Unit::class) interface EntryPoint : Parent"),
            source(
              """
              @GraphExtension(Unit::class)
              interface Child {
                @GraphExtension.Factory fun interface Factory {
                  fun create(): Child
                }
              }
              """,
            ),
            source(
              """
              @DependencyGraph interface Graph {
                @Provides fun value(): String = "after"
                val child: Child.Factory
              }
              """,
            ),
            source("fun main() = createGraph<Graph>().child.create()", "Main"),
          )
      }

    val project = fixture.gradleProject

    // Look up the getter at runtime so the caller stays unchanged.
    fun read(): String? {
      project.compileKotlin(task = ":compileKotlin")
      val child = project.invokeMain<Any>(target = null)
      val entry = child.javaClass.classLoader.loadClass("test.EntryPoint")
      val getter = entry.methods.singleOrNull { it.name == "getMessage" }
      return getter?.invoke(child) as String?
    }

    assertThat(read()).isNull()

    val file = project.rootDir.resolve("src/main/kotlin/test/Parent.kt")
    val original = file.readText()
    file.writeText("$original { val message: String }")
    assertThat(read()).isEqualTo("after")

    file.writeText(original)
    assertThat(read()).isNull()
  }
}
