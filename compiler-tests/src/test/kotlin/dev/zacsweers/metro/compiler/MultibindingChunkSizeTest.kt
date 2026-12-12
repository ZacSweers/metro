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

  private fun checkHelpers(
    entries: Int,
    expectedHelpers: Int,
    chunkSize: Int? = null,
    useCollections: Boolean = false,
  ) {
    runDynamicBoxTest("MultibindingChunkSize") {
      if (chunkSize != null) {
        appendLine("// MULTIBINDING_CHUNK_SIZE: $chunkSize")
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

      appendLine("}")
      appendLine(
        """
        fun box(): String {
          val graph = createGraph<TestGraph>()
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
