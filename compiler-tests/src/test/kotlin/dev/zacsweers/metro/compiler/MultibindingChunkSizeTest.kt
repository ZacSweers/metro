// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler

import kotlin.test.Test

class MultibindingChunkSizeTest : DynamicJvmBoxTest() {

  @Test
  fun defaultKeepsExactlyOneChunkInline() {
    checkHelpers(contributions = 64, expectedHelpers = 0)
  }

  @Test
  fun defaultSplitsOneExtraContribution() {
    checkHelpers(contributions = 65, expectedHelpers = 2)
  }

  @Test
  fun collectionsAloneCanExceedTheLimit() {
    checkHelpers(contributions = 65, expectedHelpers = 2, useCollections = true)
  }

  @Test
  fun zeroDisablesChunking() {
    checkHelpers(contributions = 65, expectedHelpers = 0, chunkSize = 0)
  }

  private fun checkHelpers(
    contributions: Int,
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

      repeat(contributions) { index ->
        if (useCollections) {
          appendLine("  @Provides @ElementsIntoSet fun items$index(): List<Int> = listOf($index)")
        } else {
          appendLine("  @Provides @IntoSet fun item$index(): Int = $index")
        }
      }

      appendLine("}")
      appendLine("fun box(): String {")
      appendLine("  val graph = createGraph<TestGraph>()")
      appendLine("  check(graph.values == (0 until $contributions).toSet())")
      appendLine("  val methods = graph.javaClass.declaredMethods")
      appendLine(
        "  check(methods.count { it.name.startsWith(\"addMultibindingChunk\") } == $expectedHelpers)",
      )
      appendLine("  return \"OK\"")
      appendLine("}")
    }
  }
}
