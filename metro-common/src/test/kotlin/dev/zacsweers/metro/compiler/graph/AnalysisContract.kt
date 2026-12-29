// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.graph

import java.util.BitSet

/**
 * The rules an [AnalysisOutput] follows, checked from the outside.
 *
 * `metro-common/lean/MetroSort.lean` models [ORDER_EDGES], [HARD_CYCLE] and [MINIMAL_DEFERRALS] and
 * proves what they imply.
 */
internal enum class ContractRule {
  /** [AnalysisOutput.componentMembers] lists each vertex a root reaches exactly once. */
  REACHABLE_VERTICES,

  /** An edge between two components points to the earlier one, so no cycle spans two of them. */
  COMPONENT_ORDER,

  /** Two vertices in one component reach each other. */
  STRONG_COMPONENTS,

  /**
   * [AnalysisOutput.hardCycle] is a cycle of eager edges, [AnalysisOutput.hardComponent] is its
   * component, and [AnalysisOutput.order] is empty.
   */
  HARD_CYCLE,

  /** No component before [AnalysisOutput.hardComponent] has a cycle of eager edges. */
  FIRST_HARD_COMPONENT,

  /** [AnalysisOutput.order] lists each reachable vertex exactly once. */
  ORDER_VERTICES,

  /** An edge points to an earlier position unless it's deferrable and its source is deferred. */
  ORDER_EDGES,

  /** [AnalysisOutput.softCycles] holds each multi-vertex component's vertices as ordered. */
  SOFT_CYCLES,

  /** Dropping any one deferred vertex brings a cycle back. */
  MINIMAL_DEFERRALS,

  /**
   * A component that one deferral can break defers only that vertex. Implicitly deferrable vertices
   * win ties, then lower ids.
   */
  SINGLE_DEFERRAL,
}

/** The first [rule] an output broke, with the vertices involved. */
internal class ContractViolation(val rule: ContractRule, val detail: String) {
  override fun toString(): String = "$rule: $detail"
}

/**
 * Checks the rules that [output] carries its own proof for. An order proves that the deferrals
 * break every cycle, and a cycle of eager edges proves that no deferrals can. Nothing here searches
 * the graph for cycles, so this works at any size.
 *
 * @return the first broken rule, or null.
 */
internal fun certificateViolation(
  input: AnalysisInput,
  output: AnalysisOutput,
): ContractViolation? = ContractCheck(input, output).certificateViolation()

/**
 * Checks every [ContractRule]. The rules beyond [certificateViolation] compare [output] against
 * every alternative, which takes cubic time per alternative. Use this on small graphs.
 *
 * @return the first broken rule, or null.
 */
internal fun contractViolation(input: AnalysisInput, output: AnalysisOutput): ContractViolation? {
  val check = ContractCheck(input, output)
  return check.certificateViolation() ?: check.searchViolation()
}

/**
 * Builds an [AnalysisInput] from edge lists. An edge `from to to` means `from` depends on `to`.
 *
 * [analyze] needs sorted rows, sorted roots, and [AnalysisInput.deferredEdges] indexed like
 * [AnalysisInput.targets]. Rows are written in target order here to keep all three.
 */
internal fun analysisInput(
  vertexCount: Int,
  eager: List<Pair<Int, Int>> = emptyList(),
  deferrable: List<Pair<Int, Int>> = emptyList(),
  implicitlyDeferrable: Set<Int> = emptySet(),
  roots: List<Int> = List(vertexCount) { it },
): AnalysisInput {
  val kinds = Array(vertexCount) { IntArray(vertexCount) { ABSENT } }

  for ([from, to] in eager) {
    kinds[from][to] = EAGER
  }

  for ([from, to] in deferrable) {
    require(kinds[from][to] == ABSENT) { "$from -> $to is listed twice." }
    kinds[from][to] = DEFERRABLE
  }

  val rowStarts = IntArray(vertexCount + 1)
  val targets = IntArray(eager.size + deferrable.size)
  val deferredEdges = BitSet(targets.size)
  var next = 0

  for (from in 0 until vertexCount) {
    rowStarts[from] = next
    for (to in 0 until vertexCount) {
      val kind = kinds[from][to]
      if (kind == ABSENT) {
        continue
      }

      if (kind == DEFERRABLE) {
        deferredEdges.set(next)
      }
      targets[next++] = to
    }
  }

  rowStarts[vertexCount] = next
  require(next == targets.size) { "An eager edge is listed twice." }

  val implicit = BitSet(vertexCount)

  for (vertex in implicitlyDeferrable) {
    implicit.set(vertex)
  }

  return AnalysisInput(
    vertexCount = vertexCount,
    rowStarts = rowStarts,
    targets = targets,
    deferredEdges = deferredEdges,
    implicitlyDeferrable = implicit,
    roots = roots.toSortedSet().toIntArray(),
  )
}

/** Renders [input] as the [analysisInput] call that rebuilds it, so a failure can be replayed. */
internal fun describe(input: AnalysisInput): String {
  val eager = ArrayList<String>()
  val deferrable = ArrayList<String>()

  for (from in 0 until input.vertexCount) {
    for (edge in input.rowStarts[from] until input.rowStarts[from + 1]) {
      val pair = "$from to ${input.targets[edge]}"
      if (input.deferredEdges.get(edge)) {
        deferrable += pair
      } else {
        eager += pair
      }
    }
  }

  val implicit = input.implicitlyDeferrable.stream().toArray().joinToString()
  return "analysisInput(" +
    "vertexCount = ${input.vertexCount}, " +
    "eager = listOf(${eager.joinToString()}), " +
    "deferrable = listOf(${deferrable.joinToString()}), " +
    "implicitlyDeferrable = setOf($implicit), " +
    "roots = listOf(${input.roots.joinToString()}))"
}

/**
 * Checks one [output] against its [input]. Call [certificateViolation] first. The search rules read
 * the component table it fills, and they assume the certificate rules hold.
 */
private class ContractCheck(private val input: AnalysisInput, private val output: AnalysisOutput) {
  private val vertexCount = input.vertexCount
  private val reachable = reachableVertices(input)
  private val componentCount = output.componentStarts.size - 1

  /** Each reachable vertex's component. [memberViolation] fills this. */
  private val componentOf = IntArray(vertexCount) { NONE }

  /** Each reachable vertex's index in [AnalysisOutput.order]. [orderViolation] fills this. */
  private val position = IntArray(vertexCount) { NONE }

  fun certificateViolation(): ContractViolation? {
    val componentViolation = memberViolation() ?: componentOrderViolation()
    if (componentViolation != null) {
      return componentViolation
    }

    val hardCycle = output.hardCycle
    if (hardCycle != null) {
      return hardCycleViolation(hardCycle)
    }

    if (output.hardComponent != null) {
      return ContractViolation(ContractRule.HARD_CYCLE, "hardComponent is set without a hardCycle")
    }

    return orderViolation() ?: softCycleViolation()
  }

  fun searchViolation(): ContractViolation? {
    val strongViolation = strongComponentViolation()
    if (strongViolation != null) {
      return strongViolation
    }

    val hardCycle = output.hardCycle
    if (hardCycle != null) {
      // analyze stops at the first hard component, so its deferrals are incomplete.
      return firstHardComponentViolation(hardCycle)
    }

    return minimalDeferralViolation() ?: singleDeferralViolation()
  }

  private fun memberViolation(): ContractViolation? {
    val rule = ContractRule.REACHABLE_VERTICES
    val starts = output.componentStarts
    val members = output.componentMembers
    val startsAtZero = starts.isNotEmpty() && starts.first() == 0
    val coversMembers = startsAtZero && starts.last() == members.size
    if (!coversMembers) {
      return ContractViolation(rule, "componentStarts ${starts.toList()} doesn't cover the members")
    }

    for (component in 0 until componentCount) {
      if (starts[component] >= starts[component + 1]) {
        return ContractViolation(rule, "component $component is empty")
      }
    }

    for (component in 0 until componentCount) {
      for (index in starts[component] until starts[component + 1]) {
        val vertex = members[index]
        if (!isReachable(vertex)) {
          return ContractViolation(rule, "no root reaches member $vertex")
        }

        if (componentOf[vertex] != NONE) {
          return ContractViolation(rule, "member $vertex is listed twice")
        }
        componentOf[vertex] = component
      }
    }

    if (members.size != reachable.cardinality()) {
      return ContractViolation(rule, "members ${members.toList()} miss a reachable vertex")
    }

    return null
  }

  private fun componentOrderViolation(): ContractViolation? {
    forEachReachableEdge { from, to, _ ->
      if (componentOf[to] > componentOf[from]) {
        return ContractViolation(
          ContractRule.COMPONENT_ORDER,
          "$from -> $to points from component ${componentOf[from]} to ${componentOf[to]}",
        )
      }
    }

    return null
  }

  private fun hardCycleViolation(cycle: IntArray): ContractViolation? {
    val rule = ContractRule.HARD_CYCLE
    if (output.order.isNotEmpty()) {
      return ContractViolation(rule, "order ${output.order.toList()} isn't empty")
    }

    if (cycle.isEmpty()) {
      return ContractViolation(rule, "hardCycle is empty")
    }

    val seen = BitSet(vertexCount)

    for (vertex in cycle) {
      if (!isReachable(vertex)) {
        return ContractViolation(rule, "no root reaches cycle vertex $vertex")
      }

      if (seen.get(vertex)) {
        return ContractViolation(rule, "cycle vertex $vertex appears twice")
      }
      seen.set(vertex)
    }

    for (index in cycle.indices) {
      val from = cycle[index]
      val to = cycle[(index + 1) % cycle.size]
      if (!hasEagerEdge(from, to)) {
        return ContractViolation(rule, "$from -> $to isn't an eager edge")
      }
    }

    val component = componentOf[cycle[0]]
    val expected =
      output.componentMembers.copyOfRange(
        output.componentStarts[component],
        output.componentStarts[component + 1],
      )
    val hardComponent = output.hardComponent
    val isCycleComponent = hardComponent != null && hardComponent.contentEquals(expected)
    if (!isCycleComponent) {
      return ContractViolation(
        rule,
        "hardComponent ${hardComponent?.toList()} isn't the cycle's component ${expected.toList()}",
      )
    }

    return null
  }

  private fun orderViolation(): ContractViolation? {
    val order = output.order

    for (index in order.indices) {
      val vertex = order[index]
      if (!isReachable(vertex)) {
        return ContractViolation(ContractRule.ORDER_VERTICES, "no root reaches $vertex")
      }

      if (position[vertex] != NONE) {
        return ContractViolation(ContractRule.ORDER_VERTICES, "$vertex is ordered twice")
      }
      position[vertex] = index
    }

    if (order.size != reachable.cardinality()) {
      return ContractViolation(
        ContractRule.ORDER_VERTICES,
        "order ${order.toList()} misses a reachable vertex",
      )
    }

    forEachReachableEdge { from, to, edge ->
      val isSoft = input.deferredEdges.get(edge) && output.deferred.get(from)
      if (!isSoft && position[to] >= position[from]) {
        return ContractViolation(
          ContractRule.ORDER_EDGES,
          "$from -> $to isn't deferred and points forward in ${order.toList()}",
        )
      }
    }

    return null
  }

  private fun softCycleViolation(): ContractViolation? {
    val slices = List(componentCount) { ArrayList<Int>() }

    for (vertex in output.order) {
      slices[componentOf[vertex]] += vertex
    }

    val expected = slices.filter { it.size > 1 }
    val actual = output.softCycles.map { it.toList() }
    if (actual != expected) {
      return ContractViolation(ContractRule.SOFT_CYCLES, "expected $expected but was $actual")
    }

    return null
  }

  private fun strongComponentViolation(): ContractViolation? {
    val reaches = closureWith(deferred = BitSet())

    for (a in 0 until vertexCount) {
      for (b in 0 until a) {
        val shareComponent = componentOf[a] != NONE && componentOf[a] == componentOf[b]
        val reachEachOther = reaches[a].get(b) && reaches[b].get(a)
        if (shareComponent && !reachEachOther) {
          return ContractViolation(
            ContractRule.STRONG_COMPONENTS,
            "$a and $b share component ${componentOf[a]} but don't reach each other",
          )
        }
      }
    }

    return null
  }

  private fun firstHardComponentViolation(hardCycle: IntArray): ContractViolation? {
    // Deferring every vertex leaves only the eager edges.
    val everyVertex = BitSet(vertexCount)
    everyVertex.set(0, vertexCount)
    val eagerReaches = closureWith(deferred = everyVertex)

    val hardComponent = componentOf[hardCycle[0]]

    for (vertex in 0 until vertexCount) {
      val isEarlier = componentOf[vertex] != NONE && componentOf[vertex] < hardComponent
      if (isEarlier && eagerReaches[vertex].get(vertex)) {
        return ContractViolation(
          ContractRule.FIRST_HARD_COMPONENT,
          "$vertex is on an eager cycle in component ${componentOf[vertex]}, before $hardComponent",
        )
      }
    }

    return null
  }

  private fun minimalDeferralViolation(): ContractViolation? {
    var vertex = output.deferred.nextSetBit(0)

    while (vertex >= 0) {
      val others = output.deferred.clone() as BitSet
      others.clear(vertex)
      if (isAcyclicWith(others)) {
        return ContractViolation(
          ContractRule.MINIMAL_DEFERRALS,
          "${output.deferred} still breaks every cycle without $vertex",
        )
      }
      vertex = output.deferred.nextSetBit(vertex + 1)
    }

    return null
  }

  private fun singleDeferralViolation(): ContractViolation? {
    for (component in 0 until componentCount) {
      val members = BitSet(vertexCount)

      for (index in output.componentStarts[component] until output.componentStarts[component + 1]) {
        members.set(output.componentMembers[index])
      }

      val chosen = output.deferred.clone() as BitSet
      chosen.and(members)
      if (chosen.isEmpty) {
        // The order already proves this component has no cycle to break.
        continue
      }

      // A component's cycles only depend on its own deferrals, so the others stay as chosen.
      val elsewhere = output.deferred.clone() as BitSet
      elsewhere.andNot(members)
      val best = bestSingleDeferral(members, elsewhere)
      if (best == NONE) {
        continue
      }

      val isBestAlone = chosen.cardinality() == 1 && chosen.get(best)
      if (!isBestAlone) {
        return ContractViolation(
          ContractRule.SINGLE_DEFERRAL,
          "component $members defers $chosen but deferring $best alone breaks its cycles",
        )
      }
    }

    return null
  }

  /**
   * Returns the highest priority vertex in [members] whose deferral alone leaves no cycle, or
   * [NONE]. [elsewhere] holds the deferrals outside [members].
   */
  private fun bestSingleDeferral(members: BitSet, elsewhere: BitSet): Int {
    for (wantImplicit in listOf(true, false)) {
      var vertex = members.nextSetBit(0)

      while (vertex >= 0) {
        if (input.implicitlyDeferrable.get(vertex) == wantImplicit) {
          val deferred = elsewhere.clone() as BitSet
          deferred.set(vertex)
          if (isAcyclicWith(deferred)) {
            return vertex
          }
        }
        vertex = members.nextSetBit(vertex + 1)
      }
    }

    return NONE
  }

  private fun isAcyclicWith(deferred: BitSet): Boolean {
    val reaches = closureWith(deferred)
    return (0 until vertexCount).none { reaches[it].get(it) }
  }

  /**
   * Returns the vertices each vertex reaches along one or more edges, once [deferred] vertices drop
   * their deferrable edges. Only edges from reachable vertices count.
   *
   * This is Warshall's closure. It's written out here so that these checks share no code with
   * [IntCycleChecker] or [ReusableCycleChecker], which they exist to cross-check.
   */
  private fun closureWith(deferred: BitSet): Array<BitSet> {
    val reaches = Array(vertexCount) { BitSet(vertexCount) }

    forEachReachableEdge { from, to, edge ->
      val isSoft = input.deferredEdges.get(edge) && deferred.get(from)
      if (!isSoft) {
        reaches[from].set(to)
      }
    }

    for (via in 0 until vertexCount) {
      for (from in 0 until vertexCount) {
        if (reaches[from].get(via)) {
          reaches[from].or(reaches[via])
        }
      }
    }

    return reaches
  }

  private fun isReachable(vertex: Int): Boolean {
    val isVertex = vertex in 0 until vertexCount
    return isVertex && reachable.get(vertex)
  }

  private fun hasEagerEdge(from: Int, to: Int): Boolean {
    for (edge in input.rowStarts[from] until input.rowStarts[from + 1]) {
      val isEagerEdge = input.targets[edge] == to && !input.deferredEdges.get(edge)
      if (isEagerEdge) {
        return true
      }
    }

    return false
  }

  /** Calls [action] with each edge whose source a root reaches. Its target is reachable too. */
  private inline fun forEachReachableEdge(action: (from: Int, to: Int, edge: Int) -> Unit) {
    var from = reachable.nextSetBit(0)

    while (from >= 0) {
      for (edge in input.rowStarts[from] until input.rowStarts[from + 1]) {
        action(from, input.targets[edge], edge)
      }
      from = reachable.nextSetBit(from + 1)
    }
  }
}

/** Returns the vertices that [AnalysisInput.roots] reach, found with a plain worklist. */
private fun reachableVertices(input: AnalysisInput): BitSet {
  val reachable = BitSet(input.vertexCount)
  val pending = ArrayDeque<Int>()

  for (root in input.roots) {
    reachable.set(root)
    pending.addLast(root)
  }

  while (pending.isNotEmpty()) {
    val from = pending.removeLast()

    for (edge in input.rowStarts[from] until input.rowStarts[from + 1]) {
      val to = input.targets[edge]
      if (!reachable.get(to)) {
        reachable.set(to)
        pending.addLast(to)
      }
    }
  }

  return reachable
}

private const val NONE = -1
private const val ABSENT = 0
private const val EAGER = 1
private const val DEFERRABLE = 2
