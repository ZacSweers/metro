// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
/*
 * Copyright (C) 2021 Square, Inc.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package dev.zacsweers.metro.compiler.graph

import androidx.collection.MutableScatterMap
import com.google.common.truth.Truth.assertThat
import dev.zacsweers.metro.compiler.tracing.TraceScope
import java.util.SortedSet
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.test.fail
import org.jetbrains.annotations.TestOnly

class MetroSortTest : TraceScope by TraceScope.noop() {
  @Test
  fun metroSortChecksForCancellation() {
    val adjacency = sortedMapOf<String, SortedSet<String>>()
    repeat(300) { index -> adjacency[index.toString()] = sortedSetOf() }
    var checks = 0

    assertFailsWith<TestCancellationException> {
      metroSort(
        fullAdjacency = adjacency,
        isDeferrable = { _, _ -> false },
        onCycle = { fail("cycle") },
        ensureActive = {
          if (++checks == 2) throw TestCancellationException()
        },
      )
    }
    assertEquals(2, checks)
  }

  @Test
  fun adjacencyBuildChecksForCancellation() {
    val bindings = MutableScatterMap<String, Any>()
    repeat(300) { index -> bindings[index.toString()] = Any() }
    var checks = 0

    assertFailsWith<TestCancellationException> {
      buildFullAdjacency(
        map = bindings,
        sourceToTarget = { emptyList() },
        ensureActive = {
          if (++checks == 2) throw TestCancellationException()
        },
        onMissing = { _, _ -> fail("missing") },
      )
    }
    assertEquals(2, checks)
  }

  @Test
  fun candidateSortingChecksForCancellation() {
    val adjacency = sortedMapOf<String, SortedSet<String>>()
    repeat(300) { index ->
      adjacency[index.toString()] = sortedSetOf(((index + 1) % 300).toString())
    }
    var sortingStarted = false

    assertFailsWith<TestCancellationException> {
      metroSort(
        fullAdjacency = adjacency,
        isDeferrable = { _, _ -> true },
        onCycle = { fail("cycle") },
        isImplicitlyDeferrable = {
          sortingStarted = true
          false
        },
        ensureActive = {
          if (sortingStarted) throw TestCancellationException()
        },
      )
    }

    assertTrue(sortingStarted)
  }

  @Test
  fun emptyEdges() {
    val unsorted = listOf("a", "b", "c")
    val sorted = listOf("a", "b", "c")
    val sourceToTarget = edges()
    val actual = unsorted.topologicalSort(sourceToTarget)
    assertTrue(sorted.isTopologicallySorted(sourceToTarget))
    assertEquals(sorted, actual)
  }

  @Test
  fun alreadySorted() {
    val sourceToTarget = edges("ba", "cb")
    val unsorted = listOf("a", "b", "c")
    val sorted = listOf("a", "b", "c")
    val actual = unsorted.topologicalSort(sourceToTarget)
    assertTrue(sorted.isTopologicallySorted(sourceToTarget))
    assertEquals(sorted, actual)
  }

  @Test
  fun happyPath() {
    assertTopologicalSort(unsorted = listOf("a", "b"), sorted = listOf("b", "a"), "ab")
    assertTopologicalSort(
      unsorted = listOf("b", "c", "d", "a"),
      sorted = listOf("a", "b", "c", "d"),
      "ba",
      "ca",
      "db",
      "dc",
    )
    assertTopologicalSort(
      unsorted = listOf("d", "b", "c", "a"),
      sorted = listOf("a", "b", "c", "d"),
      "ba",
      "ca",
      "db",
      "dc",
    )
    assertTopologicalSort(
      unsorted = listOf("a", "b", "c", "d", "e"),
      sorted = listOf("d", "c", "a", "e", "b"),
      "be",
      "bc",
      "ec",
      "ac",
      "cd",
      "ad",
    )
  }

  @Test
  fun cycleCrashes() {
    val exception =
      assertFailsWith<IllegalArgumentException> {
        val _ = listOf("a", "b").topologicalSort(edges("ab", "ba"))
      }
    assertThat(exception)
      .hasMessageThat()
      .isEqualTo(
        """
        |No topological ordering is possible for these items:
        |  a (b)
        |  b (a)
        """
          .trimMargin(),
      )
  }

  @Test
  fun elementConsumedButNotDeclaredCrashes() {
    val exception =
      assertFailsWith<IllegalArgumentException> {
        val _ = listOf("a", "b").topologicalSort(edges("ab", "ac"))
      }
    assertThat(exception)
      .hasMessageThat()
      .isEqualTo(
        """
        |No element for c found for a
        """
          .trimMargin(),
      )
  }

  @Test
  fun exceptionMessageOnlyIncludesProblematicItems() {
    val exception =
      assertFailsWith<IllegalArgumentException> {
        val _ =
          listOf("a", "b", "c", "d", "e")
            .topologicalSort(edges("ab", "bc", "da", "de", "db", "ed", "ef"))
      }
    assertThat(exception)
      .hasMessageThat()
      .isEqualTo(
        """
        |No element for f found for e
        """
          .trimMargin(),
      )
  }

  @Test
  fun deterministicWhenThereAreNoEdges() {
    val unsorted = listOf("c", "a", "b")
    val expected = listOf("a", "b", "c")

    val actual = unsorted.topologicalSort(edges())

    assertEquals(expected, actual)
    assertTrue(actual.isTopologicallySorted(edges()))
  }

  /**
   * ```
   * a
   * ├──▶ b
   * └──▶ c
   * ```
   *
   * After 'a' is processed both 'b' and 'c' are ready. Dequeue 'b' before 'c' because 'b' < 'c'
   * according to Comparable order.
   */
  @Test
  fun deterministicTieBreakWhenMultipleNodesReadyTogether() {
    val sourceToTarget = edges("ab", "ac")

    val unsorted = listOf("c", "a", "b")
    val expected = listOf("b", "c", "a")

    val actual = unsorted.topologicalSort(sourceToTarget)

    assertEquals(expected, actual)
    assertTrue(actual.isTopologicallySorted(sourceToTarget))
  }

  @Test
  fun priorityQueueChoosesSmallestReadyVertexFirst() {
    /**
     * ```
     *        root
     *      /  |  \
     *    v1   …   v5           all ready at the same time
     * ```
     */
    val deps = edges("rv1", "rv2", "rv3", "rv4", "rv5")

    val expected = listOf("v1", "v2", "v3", "v4", "v5", "r")

    repeat(1000) {
      val shuffled = expected.shuffled()
      val actual = shuffled.topologicalSort(deps)

      assertTrue(actual.isTopologicallySorted(deps))
      assertEquals(expected, actual)
    }
  }

  /**
   * Inside‑component ordering test.
   *
   * One SCC with a deferrable edge is *not* an error, but we want its vertices returned in natural
   * order.
   *
   * ```
   * a  --(deferrable)-->  b
   * ^                     |
   * +--------- strict ----+
   * ```
   *
   * Without vertices.sorted() Tarjan’s pop order is b,a.
   */
  @Test
  fun verticesInsideComponentComeOutInNaturalOrder() {
    val full =
      sortedMapOf(
        "a" to typedSortedSetOf("b"), // deferrable
        "b" to typedSortedSetOf("a"), // strict
      )
    val isDeferrable = { f: String, t: String -> f == "a" && t == "b" }

    val result =
      metroSort(fullAdjacency = full, isDeferrable = isDeferrable, onCycle = { fail("cycle") })
        .sortedKeys

    assertEquals(listOf("a", "b"), result)
  }

  @Test
  fun reachabilityWithRoots() {
    // Graph structure:
    // a -> b -> c
    // d -> e
    // f (isolated)
    val fullAdjacency =
      sortedMapOf(
        "a" to typedSortedSetOf("b"),
        "b" to typedSortedSetOf("c"),
        "c" to typedSortedSetOf(),
        "d" to typedSortedSetOf("e"),
        "e" to typedSortedSetOf(),
        "f" to typedSortedSetOf(),
      )

    // Test 1: Start from "a" - should only reach a, b, c
    val resultFromA =
      metroSort(
        fullAdjacency = fullAdjacency,
        isDeferrable = { _, _ -> false },
        onCycle = { fail("No cycles expected") },
        roots = typedSortedSetOf("a"),
      )

    assertEquals(setOf("c", "b", "a"), resultFromA.reachableKeys)
    assertEquals(listOf("c", "b", "a"), resultFromA.sortedKeys)

    // Test 2: Start from "d" - should only reach d, e
    val resultFromD =
      metroSort(
        fullAdjacency = fullAdjacency,
        isDeferrable = { _, _ -> false },
        onCycle = { fail("No cycles expected") },
        roots = typedSortedSetOf("d"),
      )

    assertEquals(setOf("d", "e"), resultFromD.reachableKeys)
    assertEquals(listOf("e", "d"), resultFromD.sortedKeys)

    // Test 3: Start from "f" - should only reach f
    val resultFromF =
      metroSort(
        fullAdjacency = fullAdjacency,
        isDeferrable = { _, _ -> false },
        onCycle = { fail("No cycles expected") },
        roots = typedSortedSetOf("f"),
      )

    assertEquals(setOf("f"), resultFromF.reachableKeys)
    assertEquals(listOf("f"), resultFromF.sortedKeys)

    // Test 4: Multiple roots - should reach union of reachable sets
    val resultFromMultiple =
      metroSort(
        fullAdjacency = fullAdjacency,
        isDeferrable = { _, _ -> false },
        onCycle = { fail("No cycles expected") },
        roots = typedSortedSetOf("a", "d"),
      )

    assertEquals(setOf("a", "b", "c", "d", "e"), resultFromMultiple.reachableKeys)
    assertEquals(listOf("c", "b", "a", "e", "d"), resultFromMultiple.sortedKeys)

    // Test 5: Empty roots - should process entire graph
    val resultNoRoots =
      metroSort(
        fullAdjacency = fullAdjacency,
        isDeferrable = { _, _ -> false },
        onCycle = { fail("No cycles expected") },
      )

    assertEquals(fullAdjacency.keys, resultNoRoots.reachableKeys)
    assertEquals(listOf("c", "b", "a", "e", "d", "f"), resultNoRoots.sortedKeys)
  }

  @Test
  fun reachabilityWithCycles() {
    // Graph with a cycle reachable from one root but not another
    // a -> b -> c -> b (cycle)
    // d -> e
    val fullAdjacency =
      sortedMapOf(
        "a" to typedSortedSetOf("b"),
        "b" to typedSortedSetOf("c"),
        "c" to typedSortedSetOf("b"), // cycle back to b
        "d" to typedSortedSetOf("e"),
        "e" to typedSortedSetOf(),
      )

    // Test 1: Starting from "a" should detect the cycle
    assertFailsWith<IllegalArgumentException> {
      val _ =
        metroSort(
          fullAdjacency = fullAdjacency,
          isDeferrable = { _, _ -> false },
          onCycle = { cycle -> throw IllegalArgumentException("Cycle detected: $cycle") },
          roots = typedSortedSetOf("a"),
        )
    }

    // Test 2: Starting from "d" should NOT detect the cycle (it's unreachable)
    val resultFromD =
      metroSort(
        fullAdjacency = fullAdjacency,
        isDeferrable = { _, _ -> false },
        onCycle = { fail("Should not detect cycle from d") },
        roots = typedSortedSetOf("d"),
      )

    assertEquals(setOf("e", "d"), resultFromD.reachableKeys)
    assertEquals(listOf("e", "d"), resultFromD.sortedKeys)
  }

  @Test
  fun reachabilityWithDeferrableCycles() {
    // Graph with a deferrable cycle
    // a -> b --(deferrable)--> c -> b
    val fullAdjacency =
      sortedMapOf(
        "a" to typedSortedSetOf("b"),
        "b" to typedSortedSetOf("c"),
        "c" to typedSortedSetOf("b"),
      )

    val isDeferrable = { from: String, to: String -> from == "b" && to == "c" }

    val result =
      metroSort(
        fullAdjacency = fullAdjacency,
        isDeferrable = isDeferrable,
        onCycle = { fail("Should handle deferrable cycle") },
        roots = typedSortedSetOf("a"),
      )

    assertEquals(setOf("a", "b", "c"), result.reachableKeys)
    // b is deferred due to the cycle
    assertEquals(setOf("b"), result.deferredTypes)
    assertTrue(result.sortedKeys.containsAll(listOf("a", "b", "c")))
  }

  @Test
  fun reachabilityPreservesNaturalOrderWithinComponents() {
    // Similar to verticesInsideComponentComeOutInNaturalOrder but with roots
    val full =
      sortedMapOf(
        "a" to typedSortedSetOf("b"), // deferrable
        "b" to typedSortedSetOf("a"), // strict
        "c" to typedSortedSetOf("a"), // c is a root that points to the cycle
      )

    val isDeferrable = { f: String, t: String -> f == "a" && t == "b" }

    val result =
      metroSort(
        fullAdjacency = full,
        isDeferrable = isDeferrable,
        onCycle = { fail("cycle") },
        roots = typedSortedSetOf("c"),
      )

    assertEquals(setOf("a", "b", "c"), result.reachableKeys)
    // Should maintain natural order within the component
    val aIndex = result.sortedKeys.indexOf("a")
    val bIndex = result.sortedKeys.indexOf("b")
    assertTrue(aIndex < bIndex, "Expected a before b in sorted order. Was ${result.sortedKeys}")
  }

  /**
   * Tests that reproduce the issue from https://github.com/ZacSweers/metro/issues/651 where
   * vertices within an SCC weren't being ordered correctly
   */
  @Test
  fun verticesWithinSCCAreOrderedCorrectlyInLargerGraph() {
    // We have a larger graph where _some_ vertices form an SCC due to a deferrable cycle.
    // The SCC as a whole is positioned correctly in the graph, but the vertices
    // within the SCC need to be ordered by their dependencies, not alphabetically

    // Graph structure:
    // External dependencies:
    //   CommonUtil (no deps)
    //   SharedService (no deps)
    //
    // SCC with deferrable cycle:
    //   Service1 → Service2
    //   Service2 → Service3 (deferrable edge via Provider)
    //   Service3 → Service1
    //
    // External dependents:
    //   Client → Service1
    //   Client → SharedService

    val fullAdjacency =
      sortedMapOf(
        "CommonUtil" to typedSortedSetOf(),
        "SharedService" to typedSortedSetOf(),
        "Service1" to typedSortedSetOf("Service2", "CommonUtil"),
        "Service2" to typedSortedSetOf("Service3"), // deferrable - () -> Service3
        "Service3" to typedSortedSetOf("Service1", "SharedService"),
        "Client" to typedSortedSetOf("Service1", "SharedService"),
      )

    val isDeferrable = { from: String, to: String -> from == "Service2" && to == "Service3" }

    val result =
      metroSort(
        fullAdjacency = fullAdjacency,
        isDeferrable = isDeferrable,
        onCycle = { fail("Should handle deferrable cycle") },
      )

    // Service2 should be deferred
    assertEquals(setOf("Service2"), result.deferredTypes)

    assertEquals(
      listOf("CommonUtil", "SharedService", "Service2", "Service1", "Service3", "Client"),
      result.sortedKeys,
    )
  }

  @Test
  fun `vertices in SCC with only deferrable edges are ordered correctly`() {
    // A → B (deferrable)
    // B → C (deferrable)
    // C → A (deferrable)

    val fullAdjacency =
      sortedMapOf(
        "A" to typedSortedSetOf("B"),
        "B" to typedSortedSetOf("C"),
        "C" to typedSortedSetOf("A"),
      )

    val result =
      metroSort(
        fullAdjacency = fullAdjacency,
        // All edges are deferrable
        isDeferrable = { _, _ -> true },
        onCycle = { fail("Should handle all-deferrable cycle") },
      )

    // All vertices should be present
    // When all edges are deferrable, removing them leaves no edges
    // Ready = {A,C}. We prefer deferred nodes first -> A.
    // Ready = {C} → C; this unlocks B -> B.
    // So it goes A (deferred), C (first that depends on A), B (remainer)
    assertEquals(listOf("A", "C", "B"), result.sortedKeys)
  }

  @Test
  fun `deferrable edge breaks cycle correctly`() {
    // Simple test:
    // A depends on B via Provider (deferrable)
    // B depends on A directly (non-deferrable)

    val fullAdjacency = sortedMapOf("A" to typedSortedSetOf("B"), "B" to typedSortedSetOf("A"))

    val isDeferrable = { from: String, to: String -> from == "A" && to == "B" }

    val result =
      metroSort(
        fullAdjacency = fullAdjacency,
        isDeferrable = isDeferrable,
        onCycle = { fail("Should handle deferrable cycle") },
      )

    // Both should be present
    assertEquals(listOf("A", "B"), result.sortedKeys)

    // A should be deferred since it has the deferrable edge
    assertEquals(setOf("A"), result.deferredTypes)
  }

  @Test
  fun `eager cycles with many deferral candidates take linear traversal work`() {
    // Cancellation polls count graph work without depending on wall-clock timing.
    fun sortChecks(vertexCount: Int): Int {
      val adjacency = sortedMapOf<Int, SortedSet<Int>>()
      repeat(vertexCount) { vertex ->
        adjacency[vertex] = sortedSetOf((vertex + 1) % vertexCount, (vertex + 2) % vertexCount)
      }
      var checks = 0
      var reportedCycle: List<Int>? = null

      // Every candidate leaves the eager ring intact after masking its deferred chord.
      val failure =
        assertFailsWith<IllegalArgumentException> {
          metroSort(
            fullAdjacency = adjacency,
            isDeferrable = { from, to -> to == (from + 2) % vertexCount },
            onCycle = { cycle ->
              reportedCycle = cycle
              throw IllegalArgumentException("hard cycle")
            },
            ensureActive = { checks++ },
          )
        }
      assertEquals("hard cycle", failure.message)
      assertEquals(adjacency.keys, reportedCycle?.toSet())
      return checks
    }

    val smaller = sortChecks(128)
    val larger = sortChecks(256)
    assertTrue(larger < smaller * 3, "Traversal checks grew from $smaller to $larger")
  }

  @Test
  fun `traversal visits grow linearly for two linked provider rings`() {
    fun sortChecks(size: Int): Int {
      val middle = size / 2
      val adjacency = sortedMapOf<Int, SortedSet<Int>>()

      repeat(size) { vertex ->
        adjacency[vertex] = sortedSetOf((vertex + size - 1) % size)
      }

      // Close each half of the ring to make two cycles in one component.
      adjacency.getValue(0) += middle - 1
      adjacency.getValue(middle) += size - 1

      val preferred = setOf(1, middle + 1)
      var checks = 0
      val result =
        metroSort(
          fullAdjacency = adjacency,
          isDeferrable = { _, _ -> true },
          isImplicitlyDeferrable = preferred::contains,
          onCycle = { fail("Deferring one binding in each ring breaks every cycle") },
          ensureActive = { checks++ },
        )

      assertEquals(preferred, result.deferredTypes)
      return checks
    }

    val smaller = sortChecks(128)
    val larger = sortChecks(256)
    assertTrue(larger < smaller * 3, "Traversal checks grew from $smaller to $larger")
  }

  @Test
  fun `a sole deferral candidate can still leave a hard cycle`() {
    val adjacency =
      sortedMapOf(
        "A" to typedSortedSetOf("B"),
        "B" to typedSortedSetOf("A", "C"),
        "C" to typedSortedSetOf("A"),
      )
    var reportedCycle: List<String>? = null

    // Masking B's edge to C leaves the eager A-B cycle intact.
    assertFailsWith<IllegalArgumentException> {
      metroSort(
        fullAdjacency = adjacency,
        isDeferrable = { from, to -> from == "B" && to == "C" },
        onCycle = { cycle ->
          reportedCycle = cycle
          throw IllegalArgumentException("hard cycle")
        },
      )
    }
    assertEquals(setOf("A", "B", "C"), reportedCycle?.toSet())
  }

  @Test
  fun `the first successful singleton keeps implicit deferral priority`() {
    val adjacency =
      sortedMapOf(
        "A" to typedSortedSetOf("B"),
        "B" to typedSortedSetOf("C"),
        "C" to typedSortedSetOf("A"),
      )

    val result =
      metroSort(
        fullAdjacency = adjacency,
        isDeferrable = { _, _ -> true },
        isImplicitlyDeferrable = { it == "C" },
        onCycle = { fail("Every singleton breaks this cycle") },
      )

    assertEquals(setOf("C"), result.deferredTypes)
  }

  @Test
  fun `a later singleton can break overlapping cycles`() {
    // Only the last candidate Z can break both cycles on its own.
    val adjacency =
      sortedMapOf(
        "A" to typedSortedSetOf("Z"),
        "B" to typedSortedSetOf("Z"),
        "Z" to typedSortedSetOf("A", "B"),
      )

    val result =
      metroSort(
        fullAdjacency = adjacency,
        isDeferrable = { _, _ -> true },
        onCycle = { fail("Deferring Z breaks both cycles") },
      )

    assertEquals(setOf("Z"), result.deferredTypes)
  }

  @Test
  fun `multiple deferrals still remove redundant candidates`() {
    val adjacency =
      sortedMapOf(
        "A" to typedSortedSetOf("B"),
        "B" to typedSortedSetOf("A", "C"),
        "C" to typedSortedSetOf("A", "B"),
      )
    val deferredEdges = mapOf("A" to setOf("B"), "B" to setOf("C"), "C" to setOf("A"))

    val result =
      metroSort(
        fullAdjacency = adjacency,
        isDeferrable = { from, to -> to in deferredEdges.getValue(from) },
        onCycle = { fail("Deferring A and B breaks both cycles") },
      )

    assertEquals(setOf("A", "B"), result.deferredTypes)
  }

  @Test
  fun `hard cycle still reports correctly`() {
    val fullAdjacency =
      sortedMapOf(
        "String" to typedSortedSetOf("Int"),
        "Int" to typedSortedSetOf("Double"),
        "Double" to typedSortedSetOf("String"),
      )

    val isDeferrable = { _: String, _: String -> false } // No deferrable edges

    val exception =
      assertFailsWith<IllegalArgumentException> {
        val _ =
          metroSort(
            fullAdjacency = fullAdjacency,
            isDeferrable = isDeferrable,
            onCycle = { cycle ->
              throw IllegalArgumentException("Hard cycle detected: ${cycle.sorted()}")
            },
          )
      }

    // The cycle should be detected and reported with all three vertices
    assertThat(exception).hasMessageThat().contains("Hard cycle detected: [Double, Int, String]")
  }

  @Test
  fun `complex SCC with partial deferrable edges`() {
    // Complex case: some edges in the SCC are deferrable, some aren't
    // This tests that we handle partial deferrability correctly

    // W → X (non-deferrable)
    // X → Y (deferrable)
    // Y → Z (non-deferrable)
    // Z → W (non-deferrable)

    val fullAdjacency =
      sortedMapOf(
        "W" to typedSortedSetOf("X"),
        "X" to typedSortedSetOf("Y"),
        "Y" to typedSortedSetOf("Z"),
        "Z" to typedSortedSetOf("W"),
      )

    val isDeferrable = { from: String, to: String -> from == "X" && to == "Y" }

    val result =
      metroSort(
        fullAdjacency = fullAdjacency,
        isDeferrable = isDeferrable,
        onCycle = { fail("Should handle deferrable cycle") },
      )

    // When we ignore X→Y, we have: W→X, Y→Z→W
    // This creates a topological order: X (no deps), then W, Z, Y (in cycle Y→Z→W)
    // The actual result [X, W, Z, Y] makes sense:
    // - X has no dependencies when we ignore X→Y
    // - Then comes the cycle Y→Z→W, which when topologically sorted gives W, Z, Y
    assertEquals(listOf("X", "W", "Z", "Y"), result.sortedKeys)

    // X should be deferred
    assertEquals(setOf("X"), result.deferredTypes)
  }

  @Test
  fun `multiple SCCs with different characteristics`() {
    // Test multiple SCCs in the same graph
    // SCC1: A ↔ B (with deferrable edge)
    // SCC2: C → D → E → C (no deferrable edges)
    // Connection: B → C

    val fullAdjacency =
      sortedMapOf(
        "A" to typedSortedSetOf("B"), // deferrable
        "B" to typedSortedSetOf("A", "C"), // B→A is non-deferrable
        "C" to typedSortedSetOf("D"),
        "D" to typedSortedSetOf("E"),
        "E" to typedSortedSetOf("C"),
      )

    val isDeferrable = { from: String, to: String -> from == "A" && to == "B" }

    val exception =
      assertFailsWith<IllegalArgumentException> {
        val _ =
          metroSort(
            fullAdjacency = fullAdjacency,
            isDeferrable = isDeferrable,
            onCycle = { cycle ->
              throw IllegalArgumentException("Hard cycle detected: ${cycle.sorted()}")
            },
          )
      }

    // SCC2 (C,D,E) has no deferrable edges, so it should cause a hard cycle error
    assertThat(exception).hasMessageThat().contains("Hard cycle detected: [C, D, E]")
  }

  private fun assertTopologicalSort(
    unsorted: List<String>,
    sorted: List<String>,
    vararg edges: String,
  ) {
    val sourceToTarget = edges(*edges)
    assertFalse(unsorted.isTopologicallySorted(sourceToTarget))
    assertTrue(sorted.isTopologicallySorted(sourceToTarget))

    val actual = unsorted.topologicalSort(sourceToTarget)

    assertTrue(actual.isTopologicallySorted(sourceToTarget))
    assertEquals(sorted, actual)
  }

  // stdlib exposes the impl type https://youtrack.jetbrains.com/issue/KT-20972/
  private fun <T : Comparable<T>> typedSortedSetOf(vararg elements: T): SortedSet<T> {
    return sortedSetOf(*elements)
  }

  /** Each string is two characters, source and destination of an edge. */
  private fun edges(vararg edges: String): (String) -> List<String> {
    return { node: String -> edges.filter { it.startsWith(node) }.map { it.substring(1) } }
  }
}

private class TestCancellationException : RuntimeException()

/**
 * Returns a new list where each element is preceded by its results in [sourceToTarget]. The first
 * element will return no values in [sourceToTarget].
 *
 * Modifications from Zipline
 * - Add [onMissing] check
 * - Add [onCycle] for customizing how cycle errors are handled
 * - Add [isDeferrable] for indicating deferrable dependencies
 * - Implementation modified to instead use a Tarjan-processed SCC DAG
 *
 * @param sourceToTarget a function that returns nodes that should precede the argument in the
 *   result.
 * @see <a href="Adapted from
 *   https://github.com/cashapp/zipline/blob/30ca7c9d782758737e9d20e8d9505930178d1992/zipline/src/hostMain/kotlin/app/cash/zipline/internal/topologicalSort.kt">Adapted
 *   from Zipline's implementation</a>
 */
@TestOnly
private fun <T : Comparable<T>> Iterable<T>.topologicalSort(
  sourceToTarget: (T) -> Iterable<T>,
  onCycle: (List<T>) -> Nothing = { cycle ->
    val message = buildString {
      append("No topological ordering is possible for these items:")

      for (unorderedItem in cycle.reversed()) {
        append("\n  ")
        append(unorderedItem)
        val unsatisfiedDeps = sourceToTarget(unorderedItem).toSet()
        unsatisfiedDeps.joinTo(this, separator = ", ", prefix = " (", postfix = ")")
      }
    }
    throw IllegalArgumentException(message)
  },
  isDeferrable: (from: T, to: T) -> Boolean = { _, _ -> false },
  onMissing: (source: T, missing: T) -> Unit = { source, missing ->
    throw IllegalArgumentException("No element for $missing found for $source")
  },
): List<T> {
  val fakeMap =
    MutableScatterMap<T, Any>().apply {
      for (key in this@topologicalSort) {
        put(key, Any())
      }
    }
  val fullAdjacency = buildFullAdjacency(fakeMap, sourceToTarget, onMissing = onMissing)
  val topology = with(TraceScope.noop()) { metroSort(fullAdjacency, isDeferrable, onCycle) }
  return topology.sortedKeys
}

private fun <T> List<T>.isTopologicallySorted(sourceToTarget: (T) -> Iterable<T>): Boolean {
  val seenNodes = mutableSetOf<T>()
  for (node in this) {
    if (sourceToTarget(node).any { it !in seenNodes }) return false
    seenNodes.add(node)
  }
  return true
}
