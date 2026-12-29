// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.gradle.analysis

import com.google.common.graph.Graph

/**
 * Conditions that the graph analyzers' results have to meet. Each one looks at a node and its
 * neighbors, so a check needs no second implementation of the analyzer.
 *
 * `metro-common/lean/GraphAnalysis.lean` proves that a result meeting them is the right answer on
 * an acyclic graph. `LONGEST_LENGTH`, `LONGEST_PATHS`, `IMMEDIATE_DOMINATOR` and `DISTANCE_PATHS`
 * have no theorem of their own. They check the rest of a result against the proven table.
 */
internal enum class AnalysisRule {
  /** Every node has a length of at least 1. */
  HEIGHT_POSITIVE,

  /** A node's length is above each successor's. */
  HEIGHT_DROPS,

  /** A node with a length above 1 has a successor exactly one lower. */
  HEIGHT_TIGHT,

  /** The longest path length is the largest length of any node. */
  LONGEST_LENGTH,

  /**
   * The reported paths follow edges and have the longest length. None is missing below the limit.
   */
  LONGEST_PATHS,

  /** A node's dominators are itself and the dominators that all its predecessors share. */
  DOMINATOR_EQUATIONS,

  /** A node's strict dominators are its immediate dominator and that node's strict dominators. */
  IMMEDIATE_DOMINATOR,

  /** The root's path is the root alone. */
  DISTANCE_ROOT,

  /** An edge from a node with a path leads to a node with a path. */
  DISTANCE_CLOSED,

  /** That edge's target has a path at most one edge longer than its source's. */
  DISTANCE_RELAXED,

  /** A path starts at its node, follows edges backwards and ends at the root. */
  DISTANCE_PATHS,
}

internal data class AnalysisViolation(val rule: AnalysisRule, val detail: String)

/** Checks the table behind [LongestPath.lengthFrom]. `Heights` in the Lean file. */
internal fun <N : Any> heightViolation(
  graph: Graph<N>,
  lengthFrom: (N) -> Int?,
): AnalysisViolation? {
  for (node in graph.nodes()) {
    val length = lengthFrom(node) ?: 0
    if (length < 1) {
      return AnalysisViolation(AnalysisRule.HEIGHT_POSITIVE, "$node has length $length")
    }
  }

  for (node in graph.nodes()) {
    val length = lengthFrom(node)!!
    val successorLengths = graph.successors(node).map { lengthFrom(it)!! }

    if (successorLengths.any { it + 1 > length }) {
      return AnalysisViolation(
        AnalysisRule.HEIGHT_DROPS,
        "$node has $length over $successorLengths",
      )
    }

    val needsSuccessor = length > 1
    if (needsSuccessor && length - 1 !in successorLengths) {
      return AnalysisViolation(
        AnalysisRule.HEIGHT_TIGHT,
        "$node has $length over $successorLengths",
      )
    }
  }

  return null
}

/**
 * Checks [LongestPath.longestPathLength] and [LongestPath.paths] against a table that already
 * passed [heightViolation].
 */
internal fun <N : Any> longestPathsViolation(
  graph: Graph<N>,
  lengthFrom: (N) -> Int?,
  longestPathLength: Int,
  paths: List<List<N>>,
  maxPaths: Int,
): AnalysisViolation? {
  val largest = graph.nodes().maxOfOrNull { lengthFrom(it)!! } ?: 0
  if (longestPathLength != largest) {
    return AnalysisViolation(
      AnalysisRule.LONGEST_LENGTH,
      "reported $longestPathLength, the largest length is $largest",
    )
  }

  for (path in paths) {
    val followsEdges = path.zipWithNext().all { [from, to] -> graph.hasEdgeConnecting(from, to) }
    if (path.size != largest || !followsEdges) {
      return AnalysisViolation(AnalysisRule.LONGEST_PATHS, "$path isn't a path of $largest nodes")
    }
  }

  // A path of the longest length steps down the table by one each time, so the table counts them.
  val pathsFrom = mutableMapOf<N, Int>()
  fun countFrom(node: N): Int =
    pathsFrom.getOrPut(node) {
      val length = lengthFrom(node)!!
      if (length == 1) {
        1
      } else {
        graph.successors(node).filter { lengthFrom(it) == length - 1 }.sumOf(::countFrom)
      }
    }

  val longestPaths = graph.nodes().filter { lengthFrom(it) == largest }.sumOf(::countFrom)
  val expected = minOf(maxPaths, longestPaths)
  if (paths.size != expected || paths.distinct().size != paths.size) {
    return AnalysisViolation(
      AnalysisRule.LONGEST_PATHS,
      "reported ${paths.size} paths, expected $expected distinct ones",
    )
  }

  return null
}

/**
 * Checks [Dominators.dominatedBy] and [Dominators.immediateDominatorOf]. `DominatorEquations` in
 * the Lean file.
 *
 * A wrong answer can pass on a graph with a cycle. The Lean file proves that none can on an acyclic
 * graph.
 */
internal fun <N : Any> dominatorViolation(
  graph: Graph<N>,
  dominatedBy: (N) -> Set<N>,
  immediateDominatorOf: (N) -> N?,
): AnalysisViolation? {
  val nodes = graph.nodes()
  fun dominates(dominator: N, node: N): Boolean =
    dominator == node || node in dominatedBy(dominator)

  for (node in nodes) {
    if (node in dominatedBy(node)) {
      return AnalysisViolation(AnalysisRule.DOMINATOR_EQUATIONS, "$node lists itself")
    }

    val predecessors = graph.predecessors(node)
    for (dominator in nodes) {
      val sharedByPredecessors =
        predecessors.isNotEmpty() && predecessors.all { dominates(dominator, it) }
      val expected = dominator == node || sharedByPredecessors

      if (dominates(dominator, node) != expected) {
        return AnalysisViolation(
          AnalysisRule.DOMINATOR_EQUATIONS,
          "$dominator dominating $node should be $expected, predecessors are $predecessors",
        )
      }
    }
  }

  fun strictDominatorsOf(node: N): Set<N> =
    nodes.filterTo(mutableSetOf()) { it != node && node in dominatedBy(it) }

  for (node in nodes) {
    val strict = strictDominatorsOf(node)
    val immediate = immediateDominatorOf(node)
    val expected =
      if (immediate == null) {
        emptySet()
      } else {
        strictDominatorsOf(immediate) + immediate
      }

    if (strict != expected) {
      return AnalysisViolation(
        AnalysisRule.IMMEDIATE_DOMINATOR,
        "$node has strict dominators $strict and immediate dominator $immediate",
      )
    }
  }

  return null
}

/**
 * Checks [PathsToRootResult.paths], where each path runs from its node back to [root] and a node
 * the root doesn't reach has an empty one. `Distances` in the Lean file.
 */
internal fun <N : Any> distanceViolation(
  graph: Graph<N>,
  root: N,
  pathsToRoot: Map<N, List<N>>,
): AnalysisViolation? {
  fun pathOf(node: N): List<N> = pathsToRoot[node].orEmpty()

  if (pathOf(root) != listOf(root)) {
    return AnalysisViolation(AnalysisRule.DISTANCE_ROOT, "the root's path is ${pathOf(root)}")
  }

  for (node in graph.nodes()) {
    val path = pathOf(node)
    if (path.isEmpty()) {
      continue
    }

    val joinsNodeToRoot = path.first() == node && path.last() == root
    val followsEdges = path.zipWithNext().all { [to, from] -> graph.hasEdgeConnecting(from, to) }
    if (!joinsNodeToRoot || !followsEdges) {
      return AnalysisViolation(AnalysisRule.DISTANCE_PATHS, "$node has path $path")
    }

    for (successor in graph.successors(node)) {
      val successorPath = pathOf(successor)
      if (successorPath.isEmpty()) {
        return AnalysisViolation(
          AnalysisRule.DISTANCE_CLOSED,
          "$node has a path, $successor has none",
        )
      }

      if (successorPath.size > path.size + 1) {
        return AnalysisViolation(
          AnalysisRule.DISTANCE_RELAXED,
          "$successor is ${successorPath.size - 1} edges away, $node is ${path.size - 1}",
        )
      }
    }
  }

  return null
}
