// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.internal

import dev.zacsweers.metro.racetest.catching
import dev.zacsweers.metro.racetest.raceTest
import kotlin.concurrent.atomics.AtomicInt
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.concurrent.atomics.incrementAndFetch
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * Races graphs that start and close through [GraphLifecycleState].
 *
 * [FakeGraph] makes the same lifecycle calls as a generated closeable graph, in the same order.
 */
@OptIn(ExperimentalAtomicApi::class)
class GraphLifecycleStateRaceTest {
  @Test
  fun oneCloserWinsMarkClosed() = raceTest {
    val state = GraphLifecycleState()

    val wins = race(3) { state.markClosed() }

    assertEquals(1, wins.count { it })
  }

  /**
   * Children start while their parent closes. A child that got past its init callbacks is closed
   * exactly once, by the parent's cleanup or by its own refused registration.
   */
  @Test
  fun childrenStartingWhileTheirParentClosesAreClosedOnce() = raceTest {
    val parent = FakeGraph(parent = null)
    val children = List(2) { FakeGraph(parent.lifecycle) }

    val outcomes =
      race(
        { catching { children[0].start() } },
        { catching { children[1].start() } },
        { catching { parent.close() } },
      )

    assertTrue(outcomes[2].isSuccess)
    assertEquals(1, parent.stops.load())
    assertTrue(parent.lifecycle.takeChildren().isEmpty())
    for (index in children.indices) {
      val child = children[index]
      val rejection = outcomes[index].exceptionOrNull()
      if (rejection != null) {
        assertIs<IllegalStateException>(rejection)
      }

      val expectedStops =
        if (child.isStarted) {
          1
        } else {
          0
        }
      assertEquals(expectedStops, child.stops.load())
    }
  }

  /** A child that closes while it registers has to end up untracked whichever call runs first. */
  @Test
  fun childClosingWhileItRegistersIsNotLeftTracked() = raceTest {
    val parent = GraphLifecycleState()
    val child = FakeGraph(parent)

    race<Unit>({ child.start() }, { child.close() })

    assertEquals(1, child.stops.load())
    assertTrue(parent.takeChildren().isEmpty())
  }

  @Test
  fun parentAndChildClosingTogetherStopEachGraphOnce() = raceTest {
    val parent = FakeGraph(parent = null)
    val child = FakeGraph(parent.lifecycle)
    child.start()

    race<Unit>({ parent.close() }, { child.close() }, { parent.close() })

    assertEquals(1, parent.stops.load())
    assertEquals(1, child.stops.load())
    assertTrue(parent.lifecycle.takeChildren().isEmpty())
  }
}

/**
 * A closeable graph extension, reduced to its lifecycle calls. `IrGraphLifecycleGenerator` in the
 * compiler documents the generated code this follows.
 */
@OptIn(ExperimentalAtomicApi::class)
private class FakeGraph(private val parent: GraphLifecycleState?) : AutoCloseable {
  val lifecycle = GraphLifecycleState()

  /** How many times this graph ran its close callbacks. */
  val stops = AtomicInt(0)

  /** True once this graph is past the point where its init callbacks run. */
  var isStarted = false
    private set

  /** The generated init block. It throws if the parent is closed. */
  fun start() {
    parent?.checkOpen()
    isStarted = true
    parent?.addCloseableChild(this, lifecycle)
  }

  override fun close() {
    if (lifecycle.markClosed()) {
      try {
        lifecycle.closeChildren()
        stops.incrementAndFetch()
      } finally {
        parent?.removeChild(lifecycle)
      }
      lifecycle.throwCloseFailure()
    }
  }
}
