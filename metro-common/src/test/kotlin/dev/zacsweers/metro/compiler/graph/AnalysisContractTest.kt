// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.graph

import dev.zacsweers.metro.compiler.tracing.TraceScope
import java.util.BitSet
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * Checks [analyze] against [ContractRule] on every small graph, and checks that each rule rejects
 * an output that breaks it.
 */
class AnalysisContractTest : TraceScope by TraceScope.noop() {
  /**
   * Covers every input with three vertices. Each of the nine possible edges is absent, eager or
   * deferrable. Each vertex is implicitly deferrable or not, and each subset of the vertices serves
   * as the roots.
   *
   * Three vertices give at most three deferral candidates, so `findMinimalDeferralSet` never
   * removes two candidates in a row here. That takes four.
   */
  @Test
  fun `every three vertex graph follows the contract`() {
    var cases = 0
    var hardCycles = 0
    var singleDeferrals = 0
    var multipleDeferrals = 0

    for (edgeCode in 0 until THREE_VERTEX_EDGE_CODES) {
      for (implicitMask in 0 until SUBSETS_OF_THREE) {
        for (rootMask in 0 until SUBSETS_OF_THREE) {
          val input = threeVertexInput(edgeCode, implicitMask, rootMask)
          val output = analyzeOrFail(input)
          val violation = contractViolation(input, output)
          if (violation != null) {
            fail("$violation\n${describe(input)}")
          }

          // The same input must always give the same output.
          assertEquals(output.snapshot(), analyzeOrFail(input).snapshot(), describe(input))

          cases++
          when {
            output.hardCycle != null -> hardCycles++
            output.deferred.cardinality() == 1 -> singleDeferrals++
            output.deferred.cardinality() > 1 -> multipleDeferrals++
          }
        }
      }
    }

    assertEquals(THREE_VERTEX_EDGE_CODES * SUBSETS_OF_THREE * SUBSETS_OF_THREE, cases)
    // A generator that lost its cycles or its deferrable edges would pass every rule above.
    assertTrue(hardCycles > 0)
    assertTrue(singleDeferrals > 0)
    assertTrue(multipleDeferrals > 0)
  }

  @Test
  fun `a member that no root reaches is rejected`() {
    val input = analysisInput(vertexCount = 3, eager = listOf(0 to 1), roots = listOf(0))

    assertRejected(ContractRule.REACHABLE_VERTICES, input) { output ->
      output.copy(
        componentStarts = intArrayOf(0, 1, 2, 3),
        componentMembers = output.componentMembers + 2,
      )
    }
  }

  @Test
  fun `a dependency in a later component is rejected`() {
    val input = analysisInput(vertexCount = 2, eager = listOf(0 to 1))

    assertRejected(ContractRule.COMPONENT_ORDER, input) { output ->
      output.copy(componentMembers = intArrayOf(0, 1))
    }
  }

  @Test
  fun `a component of unconnected vertices is rejected`() {
    val input = analysisInput(vertexCount = 2)

    assertRejected(ContractRule.STRONG_COMPONENTS, input) { output ->
      // The matching soft cycle gets the merged component past the certificate rules.
      output.copy(componentStarts = intArrayOf(0, 2), softCycles = listOf(output.order))
    }
  }

  @Test
  fun `a hard cycle through a deferrable edge is rejected`() {
    val input = analysisInput(vertexCount = 2, eager = listOf(0 to 1), deferrable = listOf(1 to 0))

    assertRejected(ContractRule.HARD_CYCLE, input) { output ->
      output.copy(
        order = intArrayOf(),
        softCycles = emptyList(),
        hardCycle = intArrayOf(0, 1),
        hardComponent = output.componentMembers,
      )
    }
  }

  @Test
  fun `a hard cycle from a later component is rejected`() {
    val input = analysisInput(vertexCount = 2, eager = listOf(0 to 0, 1 to 1))

    assertRejected(ContractRule.FIRST_HARD_COMPONENT, input) { output ->
      output.copy(hardCycle = intArrayOf(1), hardComponent = intArrayOf(1))
    }
  }

  @Test
  fun `an order that repeats a vertex is rejected`() {
    val input = analysisInput(vertexCount = 2, eager = listOf(0 to 1))

    assertRejected(ContractRule.ORDER_VERTICES, input) { output ->
      output.copy(order = intArrayOf(1, 1))
    }
  }

  @Test
  fun `an order that puts a dependency later is rejected`() {
    val input = analysisInput(vertexCount = 2, eager = listOf(0 to 1))

    assertRejected(ContractRule.ORDER_EDGES, input) { output ->
      output.copy(order = intArrayOf(0, 1))
    }
  }

  @Test
  fun `a missing deferral is rejected`() {
    val input = analysisInput(vertexCount = 2, eager = listOf(0 to 1), deferrable = listOf(1 to 0))

    assertRejected(ContractRule.ORDER_EDGES, input) { output -> output.copy(deferred = BitSet()) }
  }

  @Test
  fun `a missing soft cycle is rejected`() {
    val input = analysisInput(vertexCount = 2, eager = listOf(0 to 1), deferrable = listOf(1 to 0))

    assertRejected(ContractRule.SOFT_CYCLES, input) { output ->
      output.copy(softCycles = emptyList())
    }
  }

  @Test
  fun `a spare deferral is rejected`() {
    val input = analysisInput(vertexCount = 2, deferrable = listOf(0 to 1, 1 to 0))
    val spare = analyze(input).copy(deferred = bitSetOf(0, 1))

    // The order still proves that no cycle is left, so the certificate rules accept it.
    assertNull(certificateViolation(input, spare))
    assertRejected(ContractRule.MINIMAL_DEFERRALS, input) { spare }
  }

  @Test
  fun `a single deferral with a higher id is rejected`() {
    val input = analysisInput(vertexCount = 2, deferrable = listOf(0 to 1, 1 to 0))

    assertRejected(ContractRule.SINGLE_DEFERRAL, input) { output ->
      output.copy(
        order = intArrayOf(1, 0),
        deferred = bitSetOf(1),
        softCycles = listOf(intArrayOf(1, 0)),
      )
    }
  }

  @Test
  fun `a single deferral that skips an implicitly deferrable vertex is rejected`() {
    val input =
      analysisInput(
        vertexCount = 2,
        deferrable = listOf(0 to 1, 1 to 0),
        implicitlyDeferrable = setOf(1),
      )

    assertRejected(ContractRule.SINGLE_DEFERRAL, input) { output ->
      output.copy(
        order = intArrayOf(0, 1),
        deferred = bitSetOf(0),
        softCycles = listOf(intArrayOf(0, 1)),
      )
    }
  }

  /** Checks that [analyze]'s own output passes and that [tamper]'s version of it breaks [rule]. */
  private fun assertRejected(
    rule: ContractRule,
    input: AnalysisInput,
    tamper: (AnalysisOutput) -> AnalysisOutput,
  ) {
    val output = analyze(input)
    assertNull(contractViolation(input, output))
    assertEquals(rule, contractViolation(input, tamper(output))?.rule)
  }

  /** Runs [analyze]. If it throws, the failure names [input] so the graph can be replayed. */
  private fun analyzeOrFail(input: AnalysisInput): AnalysisOutput =
    try {
      analyze(input)
    } catch (failure: RuntimeException) {
      fail("analyze threw: ${failure.message}\n${describe(input)}", failure)
    }

  /** Decodes [edgeCode] as nine base-3 digits, one per ordered pair of vertices. */
  private fun threeVertexInput(edgeCode: Int, implicitMask: Int, rootMask: Int): AnalysisInput {
    val eager = ArrayList<Pair<Int, Int>>()
    val deferrable = ArrayList<Pair<Int, Int>>()
    var remaining = edgeCode

    for (from in 0 until 3) {
      for (to in 0 until 3) {
        when (remaining % 3) {
          1 -> eager += from to to
          2 -> deferrable += from to to
        }
        remaining /= 3
      }
    }

    return analysisInput(
      vertexCount = 3,
      eager = eager,
      deferrable = deferrable,
      implicitlyDeferrable = verticesIn(implicitMask),
      roots = verticesIn(rootMask).toList(),
    )
  }

  private fun verticesIn(mask: Int): Set<Int> =
    (0 until 3).filterTo(LinkedHashSet()) { vertex -> mask and (1 shl vertex) != 0 }

  private fun bitSetOf(vararg vertices: Int): BitSet {
    val bits = BitSet()

    for (vertex in vertices) {
      bits.set(vertex)
    }

    return bits
  }

  /** Every field of an output as values that compare by content. */
  private fun AnalysisOutput.snapshot(): List<Any?> =
    listOf(
      order.toList(),
      deferred,
      softCycles.map { it.toList() },
      hardCycle?.toList(),
      hardComponent?.toList(),
      componentStarts.toList(),
      componentMembers.toList(),
    )

  private fun AnalysisOutput.copy(
    order: IntArray = this.order,
    deferred: BitSet = this.deferred,
    softCycles: List<IntArray> = this.softCycles,
    hardCycle: IntArray? = this.hardCycle,
    hardComponent: IntArray? = this.hardComponent,
    componentStarts: IntArray = this.componentStarts,
    componentMembers: IntArray = this.componentMembers,
  ): AnalysisOutput =
    AnalysisOutput(
      order = order,
      deferred = deferred,
      softCycles = softCycles,
      hardCycle = hardCycle,
      hardComponent = hardComponent,
      componentStarts = componentStarts,
      componentMembers = componentMembers,
    )

  private companion object {
    /** Nine ordered pairs with three states each. */
    const val THREE_VERTEX_EDGE_CODES = 19_683
    const val SUBSETS_OF_THREE = 8
  }
}
