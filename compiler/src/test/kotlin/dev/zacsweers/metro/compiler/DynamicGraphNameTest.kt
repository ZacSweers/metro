// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler

import com.google.common.truth.Truth.assertThat
import com.tschuchort.compiletesting.JvmCompilationResult
import com.tschuchort.compiletesting.SourceFile
import org.junit.Test

class DynamicGraphNameTest : MetroCompilerTest() {
  private val graph =
    source(
      """
      @DependencyGraph interface AppGraph
      @DependencyGraph interface FactoryGraph {
        @DependencyGraph.Factory interface Factory {
          fun create(): FactoryGraph
        }
      }
      @BindingContainer object Bindings
      """
        .trimIndent(),
    )

  @Test
  fun fileGraphSurvivesRelocation() {
    val caller = source("fun graph() = createDynamicGraph<AppGraph>(Bindings)", "Caller")
    val first = compile(graph, caller)
    val moved = compile(graph, caller)
    assertThat(moved.graphName("CallerKt")).isEqualTo(first.graphName("CallerKt"))
  }

  @Test
  fun collidingFileNamesSurviveSeparateCompilation() {
    val aa = caller("Aa")
    val bb = caller("BB")
    checkSeparateCompilation(aa, bb, "AaKt", "BBKt")
  }

  @Test
  fun privateCallersInSameNamedFilesKeepSeparateGraphs() {
    val first = caller("first/Caller", facade = "First")
    val second = caller("second/Caller", facade = "Second")
    checkSeparateCompilation(first, second, "First", "Second")
  }

  @Test
  fun longOwnersInSameNamedFilesKeepSeparateFactories() {
    // These files have no top-level functions, so neither needs a JVM facade.
    fun factory(owner: String) =
      caller(
        "$owner/Caller",
        body =
          """
          object $owner {
            private fun factory() = createDynamicGraphFactory<FactoryGraph.Factory>(Bindings)
            @JvmStatic fun graph() = factory().create()
          }
          """,
      )

    val first = "A" + "語".repeat(75)
    val second = "B" + "語".repeat(75)
    checkSeparateCompilation(factory(first), factory(second), first, second)
  }

  /** Keep source paths fixed when only the set of files in the IR module changes. */
  private fun caller(
    path: String,
    facade: String? = null,
    body: String = "private fun graph() = createDynamicGraph<AppGraph>(Bindings)",
  ): SourceFile =
    sourceAt(
      "$path.kt",
      buildString {
        if (facade != null) {
          appendLine("@file:JvmName(\"$facade\")")
        }

        appendLine("package test")
        appendLine("import dev.zacsweers.metro.*")
        appendLine(body)
      },
    )

  private fun checkSeparateCompilation(
    first: SourceFile,
    second: SourceFile,
    firstOwner: String,
    secondOwner: String,
  ) {
    val clean = compile(graph, first, second)
    val name = clean.graphName(secondOwner)
    assertThat(name).isNotEqualTo(clean.graphName(firstOwner))
    assertThat(name.encodeToByteArray().size).isAtMost(NESTED_CLASS_BINARY_NAME_LIMIT)

    // The previous compilation is on the classpath. Check the new output directly.
    val rebuilt = compile(second, previousCompilationResult = clean)
    assertThat(rebuilt.outputDirectory.resolve("test").list()?.asList()).contains("$name.class")
  }

  private fun JvmCompilationResult.graphName(owner: String): String {
    val method = classLoader.loadClass("test.$owner").getDeclaredMethod("graph")
    method.isAccessible = true
    return method.invoke(null).javaClass.name.substringAfterLast('.')
  }
}
