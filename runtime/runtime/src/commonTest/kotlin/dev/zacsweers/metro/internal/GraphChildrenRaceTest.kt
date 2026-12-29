// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.internal

import dev.zacsweers.metro.racetest.raceTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * Races the map operations of each platform's [GraphChildren].
 *
 * [GraphLifecycleState] relies on one thing here. A child that's being removed by several callers
 * goes to exactly one of them.
 */
class GraphChildrenRaceTest {
  @Test
  fun removeAndRemoveAllHandEachChildToOneCaller() = raceTest {
    val children = GraphChildren()
    val states = List(2) { GraphLifecycleState() }
    val graphs = List(2) { Any() }
    for (index in states.indices) {
      children.put(states[index], graphs[index])
    }

    val taken =
      race(
        { listOfNotNull(children.remove(states[0])) },
        { children.removeAll() },
        { children.removeAll() },
      )

    // remove() can only return the child that was put for its own state.
    for (removed in taken[0]) {
      assertSame(graphs[0], removed)
    }

    val handedOut = taken.flatten()
    for (graph in graphs) {
      assertEquals(1, handedOut.count { it === graph })
    }
    assertTrue(children.removeAll().isEmpty())
  }

  /** A child put during `removeAll` is either taken by it or still tracked afterwards. */
  @Test
  fun childPutDuringRemoveAllIsHandedOutOnce() = raceTest {
    val children = GraphChildren()
    val trackedState = GraphLifecycleState()
    val tracked = Any()
    children.put(trackedState, tracked)
    val lateState = GraphLifecycleState()
    val late = Any()

    val taken =
      race<List<Any>>(
        {
          children.put(lateState, late)
          emptyList()
        },
        { children.removeAll() },
      )

    // The child that was tracked all along can't be missed by the racing removeAll().
    assertEquals(1, taken[1].count { it === tracked })

    val handedOut = taken.flatten() + children.removeAll()
    assertEquals(1, handedOut.count { it === tracked })
    assertEquals(1, handedOut.count { it === late })
  }
}
