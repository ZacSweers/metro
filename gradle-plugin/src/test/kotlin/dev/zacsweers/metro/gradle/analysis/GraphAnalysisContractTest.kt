// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.gradle.analysis

import com.google.common.graph.Graph
import com.google.common.graph.GraphBuilder
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * Checks the graph analyzers against [AnalysisRule] on every acyclic graph of up to five nodes. The
 * other tests check that each rule rejects a wrong result.
 */
class GraphAnalysisContractTest {

  @Test
  fun `every acyclic graph of up to five nodes follows the contract`() {
    var graphs = 0
    var withDominator = 0
    var withMorePathsThanLimit = 0
    var withUnreachedNode = 0

    for (nodeCount in 1..MAX_NODES) {
      val orderedPairs = nodeCount * (nodeCount - 1)

      for (edgeCode in 0 until (1 shl orderedPairs)) {
        val successors = decodedSuccessors(nodeCount, edgeCode)
        if (!isAcyclic(successors)) {
          continue
        }

        graphs++
        val eagerGraph = BindingGraph.from(metadataOf(successors, root = 0)).eagerGraph

        val longestPath = LongestPath(eagerGraph)
        assertFollows(successors, heightViolation(eagerGraph, longestPath::lengthFrom))

        for (limit in PATH_LIMITS) {
          val violation =
            longestPathsViolation(
              eagerGraph,
              longestPath::lengthFrom,
              longestPath.longestPathLength,
              longestPath.paths(limit),
              limit,
            )
          assertFollows(successors, violation)
        }

        val dominators = Dominators(eagerGraph)
        val violation =
          dominatorViolation(eagerGraph, dominators::dominatedBy, dominators::immediateDominatorOf)
        assertFollows(successors, violation)

        var hasUnreachedNode = false
        for (root in 0 until nodeCount) {
          val bindingGraph = BindingGraph.from(metadataOf(successors, root))
          val paths = GraphAnalyzer(bindingGraph).computePathsToRoot().paths
          assertFollows(
            successors,
            distanceViolation(bindingGraph.eagerGraph, nodeName(root), paths),
          )

          if (paths.values.any { it.isEmpty() }) {
            hasUnreachedNode = true
          }
        }

        if (eagerGraph.nodes().any { dominators.immediateDominatorOf(it) != null }) {
          withDominator++
        }
        if (longestPath.paths(PATH_LIMITS.last()).size > PATH_LIMITS.first()) {
          withMorePathsThanLimit++
        }
        if (hasUnreachedNode) {
          withUnreachedNode++
        }
      }
    }

    assertEquals(ACYCLIC_GRAPHS, graphs)
    // The graphs have to reach the cases that make each rule do work.
    assertTrue(withDominator > 0)
    assertTrue(withMorePathsThanLimit > 0)
    assertTrue(withUnreachedNode > 0)
  }

  @Test
  fun `a length below one is rejected`() {
    val lengths = mapOf("a" to 3, "b" to 2, "c" to 0)

    assertRejected(AnalysisRule.HEIGHT_POSITIVE, heightViolation(CHAIN, lengths::get))
  }

  @Test
  fun `a length that doesn't drop along an edge is rejected`() {
    val lengths = mapOf("a" to 2, "b" to 2, "c" to 1)

    assertRejected(AnalysisRule.HEIGHT_DROPS, heightViolation(CHAIN, lengths::get))
  }

  @Test
  fun `a length with no successor one lower is rejected`() {
    val lengths = mapOf("a" to 4, "b" to 2, "c" to 1)

    assertRejected(AnalysisRule.HEIGHT_TIGHT, heightViolation(CHAIN, lengths::get))
  }

  @Test
  fun `a longest length below the table's is rejected`() {
    val violation =
      longestPathsViolation(
        CHAIN,
        CHAIN_LENGTHS::get,
        longestPathLength = 2,
        paths = listOf(listOf("a", "b", "c")),
        maxPaths = 5,
      )

    assertRejected(AnalysisRule.LONGEST_LENGTH, violation)
  }

  @Test
  fun `a longest path that skips an edge is rejected`() {
    val violation =
      longestPathsViolation(
        CHAIN,
        CHAIN_LENGTHS::get,
        longestPathLength = 3,
        paths = listOf(listOf("a", "c", "b")),
        maxPaths = 5,
      )

    assertRejected(AnalysisRule.LONGEST_PATHS, violation)
  }

  @Test
  fun `a missing longest path is rejected`() {
    val fork = graphOf("a" to "b", "a" to "c")
    val lengths = mapOf("a" to 2, "b" to 1, "c" to 1)
    val violation =
      longestPathsViolation(
        fork,
        lengths::get,
        longestPathLength = 2,
        paths = listOf(listOf("a", "b")),
        maxPaths = 5,
      )

    assertRejected(AnalysisRule.LONGEST_PATHS, violation)
  }

  @Test
  fun `a dominator that one predecessor lacks is rejected`() {
    val diamond = graphOf("a" to "b", "a" to "c", "b" to "d", "c" to "d")
    val dominated = mapOf("a" to setOf("b", "c", "d"), "b" to setOf("d"))
    val immediate = mapOf("b" to "a", "c" to "a", "d" to "b")

    assertRejected(
      AnalysisRule.DOMINATOR_EQUATIONS,
      dominatorViolation(diamond, { dominated[it].orEmpty() }, immediate::get),
    )
  }

  @Test
  fun `a missing dominator is rejected`() {
    val dominated = mapOf("a" to setOf("b"), "b" to setOf("c"))
    val immediate = mapOf("b" to "a", "c" to "b")

    assertRejected(
      AnalysisRule.DOMINATOR_EQUATIONS,
      dominatorViolation(CHAIN, { dominated[it].orEmpty() }, immediate::get),
    )
  }

  @Test
  fun `an immediate dominator that isn't the closest is rejected`() {
    val dominated = mapOf("a" to setOf("b", "c"), "b" to setOf("c"))
    val immediate = mapOf("b" to "a", "c" to "a")

    assertRejected(
      AnalysisRule.IMMEDIATE_DOMINATOR,
      dominatorViolation(CHAIN, { dominated[it].orEmpty() }, immediate::get),
    )
  }

  /**
   * `a` is on every path to `b` here. The claim below leaves that out and still passes, because the
   * equations have more than one solution once `b` and `c` point at each other.
   */
  @Test
  fun `the dominator equations accept a wrong answer on a cycle`() {
    val cycle = graphOf("a" to "b", "b" to "c", "c" to "b")
    val dominated = mapOf("b" to setOf("c"))
    val immediate = mapOf("c" to "b")

    assertNull(dominatorViolation(cycle, { dominated[it].orEmpty() }, immediate::get))
    assertTrue("b" in Dominators(cycle).dominatedBy("a"))
  }

  @Test
  fun `a root without its own path is rejected`() {
    val paths = mapOf("a" to emptyList(), "b" to listOf("b", "a"), "c" to listOf("c", "b", "a"))

    assertRejected(AnalysisRule.DISTANCE_ROOT, distanceViolation(CHAIN, "a", paths))
  }

  @Test
  fun `a path that stops short of a successor is rejected`() {
    val paths = mapOf("a" to listOf("a"), "b" to listOf("b", "a"), "c" to emptyList())

    assertRejected(AnalysisRule.DISTANCE_CLOSED, distanceViolation(CHAIN, "a", paths))
  }

  @Test
  fun `a path longer than a neighbor allows is rejected`() {
    val shortcut = graphOf("a" to "b", "b" to "c", "a" to "c")
    val paths = mapOf("a" to listOf("a"), "b" to listOf("b", "a"), "c" to listOf("c", "b", "a"))

    assertRejected(AnalysisRule.DISTANCE_RELAXED, distanceViolation(shortcut, "a", paths))
  }

  @Test
  fun `a path over a missing edge is rejected`() {
    val paths = mapOf("a" to listOf("a"), "b" to listOf("b", "a"), "c" to listOf("c", "a"))

    assertRejected(AnalysisRule.DISTANCE_PATHS, distanceViolation(CHAIN, "a", paths))
  }

  private fun assertFollows(successors: IntArray, violation: AnalysisViolation?) {
    if (violation != null) {
      fail("${violation.rule}: ${violation.detail}\n${describe(successors)}")
    }
  }

  private fun assertRejected(rule: AnalysisRule, violation: AnalysisViolation?) {
    assertEquals(rule, violation?.rule, violation?.detail)
  }

  /** A report whose bindings depend eagerly on their successors, with [root] as the graph's key. */
  private fun metadataOf(successors: IntArray, root: Int): GraphMetadata =
    graph(name = nodeName(root)) {
      for (node in successors.indices) {
        val dependencies = successors.indices.filter { successors[node].hasBit(it) }.map(::nodeName)
        binding(nodeName(node), *dependencies.toTypedArray())
      }
    }

  /** Bit `i` of [edgeCode] picks the `i`th ordered pair of distinct nodes as an edge. */
  private fun decodedSuccessors(nodeCount: Int, edgeCode: Int): IntArray {
    val successors = IntArray(nodeCount)
    var pair = 0

    for (from in 0 until nodeCount) {
      for (to in 0 until nodeCount) {
        if (from == to) {
          continue
        }

        if (edgeCode.hasBit(pair)) {
          successors[from] = successors[from] or (1 shl to)
        }
        pair++
      }
    }

    return successors
  }

  /** Removes nodes with no successors left until none remain or every one still has a successor. */
  private fun isAcyclic(successors: IntArray): Boolean {
    var remaining = (1 shl successors.size) - 1

    while (remaining != 0) {
      val next =
        successors.indices.firstOrNull { node ->
          remaining.hasBit(node) && (successors[node] and remaining) == 0
        } ?: return false
      remaining = remaining and (1 shl next).inv()
    }

    return true
  }

  private fun describe(successors: IntArray): String =
    successors.indices.joinToString { from ->
      val targets = successors.indices.filter { successors[from].hasBit(it) }.map(::nodeName)
      "${nodeName(from)} -> $targets"
    }

  private fun Int.hasBit(index: Int): Boolean = (this and (1 shl index)) != 0

  private fun nodeName(node: Int): String = "v$node"

  private companion object {
    const val MAX_NODES = 5

    /** Labeled acyclic graphs on one to five nodes: 1 + 3 + 25 + 543 + 29,281. */
    const val ACYCLIC_GRAPHS = 29_853

    /** One limit that cuts the longest paths short and one that never does. */
    val PATH_LIMITS = listOf(2, 100)

    val CHAIN: Graph<String> = graphOf("a" to "b", "b" to "c")
    val CHAIN_LENGTHS = mapOf("a" to 3, "b" to 2, "c" to 1)

    fun graphOf(vararg edges: Pair<String, String>): Graph<String> {
      val graph = GraphBuilder.directed().allowsSelfLoops(false).build<String>()
      for ([from, to] in edges) {
        graph.putEdge(from, to)
      }
      return graph
    }
  }
}
