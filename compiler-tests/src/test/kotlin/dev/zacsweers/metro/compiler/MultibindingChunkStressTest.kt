// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler

import kotlin.test.Test

// https://github.com/ZacSweers/metro/issues/3260
class MultibindingChunkStressTest : DynamicJvmBoxTest() {

  @Test
  fun largeMapWithManyDependenciesPerEntry() {
    checkLargeMap(tracing = false)
  }

  @Test
  fun tracedLargeMapWithManyDependenciesPerEntry() {
    checkLargeMap(tracing = true)
  }

  private fun checkLargeMap(tracing: Boolean) {
    runDynamicBoxTest("LargeMap") {
      if (tracing) {
        appendLine("// ENABLE_RUNTIME_TRACING")
        appendLine("import androidx.tracing.Tracer")
      }

      appendLine("@DependencyGraph interface TestGraph {")
      appendLine("  val entries: Map<Int, Int>")

      // Repeated reads of a graph input push a single accessor past the JVM method size limit.
      val entryCount = 768
      val dependencies = List(24) { "p$it" }
      val parameters = dependencies.joinToString { "$it: Int" }
      val sum = dependencies.joinToString(" + ")

      repeat(entryCount) { index ->
        val name = "item" + index.toString().padStart(4, '0')
        appendLine(
          "  @Provides @IntoMap @IntKey($index) fun $name($parameters): Int = $index + $sum",
        )
      }

      val tracerParameter =
        if (tracing) {
          ", @Provides tracer: Tracer"
        } else {
          ""
        }
      val tracerArgument =
        if (tracing) {
          ", Tracer.getStubTracer()"
        } else {
          ""
        }
      appendLine("  @DependencyGraph.Factory interface Factory {")
      appendLine("    fun create(@Provides seed: Int$tracerParameter): TestGraph")
      appendLine("  }")
      appendLine("}")
      appendLine("fun box(): String {")
      appendLine("  val graph = createGraphFactory<TestGraph.Factory>().create(1$tracerArgument)")
      appendLine("  val entries = graph.entries")
      appendLine("  check(entries.size == $entryCount)")
      appendLine("  for (i in 0 until $entryCount) {")
      appendLine("    check(entries[i] == i + ${dependencies.size})")
      appendLine("  }")
      appendLine("  return \"OK\"")
      appendLine("}")
    }
  }
}
