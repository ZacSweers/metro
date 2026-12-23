// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler

import kotlin.test.Test

/** A constructor that installs all these delegates exceeds the JVM method size limit. */
class CycleWiringStressTest : DynamicJvmBoxTest() {

  @Test
  fun independentCyclesOnGraph() {
    checkCycles(768, connectCycles = false)
  }

  @Test
  fun connectedCyclesInNestedShard() {
    checkCycles(448, connectCycles = true)
  }

  private fun checkCycles(size: Int, connectCycles: Boolean) {
    runDynamicBoxTest("CycleWiring") {
      if (connectCycles) {
        appendLine("// ENABLE_GRAPH_SHARDING: true")
        appendLine("// KEYS_PER_GRAPH_SHARD: 21")
      }

      appendLine("@SingleIn(AppScope::class) @Inject class Seed")

      // Distinct inputs keep Metro from deduplicating the factory arguments.
      val inputs =
        List(20) { index ->
            appendLine("@SingleIn(AppScope::class) @Inject class Input$index")
            "input$index: Input$index"
          }
          .joinToString()

      repeat(size) { i ->
        append("@Inject class Node$i(val self: Provider<Node$i>, ")
        if (connectCycles) {
          // The ring keeps every self-cycle in one shard. Seed lives in an earlier shard.
          append("val next: Provider<Node${(i + 1) % size}>, ")
        }
        appendLine("val seed: Seed, $inputs)")
      }

      appendLine("@DependencyGraph(AppScope::class) interface TestGraph {")
      appendLine("  val seed: Seed")
      repeat(size) { i -> appendLine("  val node$i: Node$i") }
      appendLine("}")

      appendLine("fun box(): String {")
      appendLine("  val graph = createGraph<TestGraph>()")
      appendLine("  assertSame(graph.seed, graph.node0.self().seed)")
      appendLine("  assertSame(graph.seed, graph.node${size - 1}.self().seed)")
      if (connectCycles) {
        appendLine("  assertSame(graph.seed, graph.node${size - 1}.next().seed)")
      }
      appendLine("  return \"OK\"")
      appendLine("}")
    }
  }
}
