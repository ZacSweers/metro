// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler

import kotlin.test.Test

class MultibindingChunkSizeTest : DynamicJvmBoxTest() {

  @Test
  fun defaultKeepsExactlyOneChunkInline() {
    checkHelpers(entries = 64, expectedHelpers = 0)
  }

  @Test
  fun defaultSplitsOneExtraEntry() {
    checkHelpers(entries = 65, expectedHelpers = 2)
  }

  @Test
  fun collectionsAloneCanExceedTheLimit() {
    checkHelpers(entries = 65, expectedHelpers = 2, useCollections = true)
  }

  @Test
  fun zeroDisablesChunking() {
    checkHelpers(entries = 65, expectedHelpers = 0, chunkSize = 0)
  }

  @Test
  fun untracedGraphUsesConfiguredChunkSize() {
    checkHelpers(entries = 5, expectedHelpers = 0, chunkSize = 6)
  }

  @Test
  fun tracingRoundsScaledChunkSizeDown() {
    // The tracing default rounds 6 × 0.8 down to four entries per helper.
    checkHelpers(entries = 5, expectedHelpers = 2, chunkSize = 6, tracing = true)
  }

  @Test
  fun explicitFactorOverridesTracingDefault() {
    checkHelpers(entries = 5, expectedHelpers = 0, chunkSize = 6, tracing = true, factor = 1.0f)
  }

  @Test
  fun explicitFactorScalesUntracedChunkSize() {
    checkHelpers(entries = 5, expectedHelpers = 2, chunkSize = 6, factor = 0.5f)
  }

  private fun checkHelpers(
    entries: Int,
    expectedHelpers: Int,
    chunkSize: Int? = null,
    useCollections: Boolean = false,
    tracing: Boolean = false,
    factor: Float? = null,
  ) {
    runDynamicBoxTest("MultibindingChunkSize") {
      if (chunkSize != null) {
        appendLine("// MULTIBINDING_CHUNK_SIZE: $chunkSize")
      }

      if (factor != null) {
        appendLine("// FUNCTION_CHUNKING_FACTOR: $factor")
      }

      if (tracing) {
        appendLine("// ENABLE_RUNTIME_TRACING")
        appendLine("import androidx.tracing.Tracer")
      }

      appendLine("@DependencyGraph interface TestGraph {")
      appendLine("  val values: Set<Int>")

      repeat(entries) { index ->
        if (useCollections) {
          appendLine("  @Provides @ElementsIntoSet fun items$index(): List<Int> = listOf($index)")
        } else {
          appendLine("  @Provides @IntoSet fun item$index(): Int = $index")
        }
      }

      val createGraph =
        if (tracing) {
          appendLine("  @DependencyGraph.Factory interface Factory {")
          appendLine("    fun create(@Provides tracer: Tracer): TestGraph")
          appendLine("  }")
          "createGraphFactory<TestGraph.Factory>().create(Tracer.getStubTracer())"
        } else {
          "createGraph<TestGraph>()"
        }

      appendLine("}")
      appendLine(
        """
        fun box(): String {
          val graph = $createGraph
          assertEquals((0 until $entries).toSet(), graph.values)
          val helperCount = graph.javaClass.declaredMethods.count { it.name.startsWith("addMultibindingChunk") }
          assertEquals($expectedHelpers, helperCount)
          return "OK"
        }
        """
          .trimIndent(),
      )
    }
  }
}
