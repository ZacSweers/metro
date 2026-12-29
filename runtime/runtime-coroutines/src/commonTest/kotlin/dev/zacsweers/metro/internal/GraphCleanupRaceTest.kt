// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
@file:OptIn(ExperimentalMetroApi::class, ExperimentalMetroCoroutinesApi::class)

package dev.zacsweers.metro.internal

import dev.zacsweers.metro.ExperimentalMetroApi
import dev.zacsweers.metro.ExperimentalMetroCoroutinesApi
import dev.zacsweers.metro.SuspendCloseableGraph
import dev.zacsweers.metro.racetest.catchingSuspending
import dev.zacsweers.metro.racetest.raceTest
import kotlin.concurrent.atomics.AtomicInt
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.concurrent.atomics.incrementAndFetch
import kotlin.coroutines.cancellation.CancellationException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/**
 * Races graphs whose `close()` suspends against the children that register with them.
 *
 * The fakes make the same lifecycle calls as generated closeable graphs, in the same order.
 */
@OptIn(ExperimentalAtomicApi::class)
class GraphCleanupRaceTest {
  /**
   * A graph whose `close()` suspends tracks both kinds of child. A child that got past its init
   * callbacks is closed exactly once, by the parent's cleanup or by its own refused registration.
   */
  @Test
  fun childrenStartingWhileTheirParentClosesAreClosedOnce() = raceTest {
    val parent = FakeSuspendGraph(parent = null)
    val suspendChild = FakeSuspendGraph(parent.lifecycle)
    val blockingChild = FakeBlockingGraph(parent.lifecycle)

    val outcomes =
      raceSuspending(
        { catchingSuspending { suspendChild.start() } },
        { catchingSuspending { blockingChild.start() } },
        { catchingSuspending { parent.close() } },
      )

    assertTrue(outcomes[2].isSuccess)
    assertEquals(1, parent.stops.load())
    assertTrue(parent.lifecycle.takeChildren().isEmpty())
    for (index in 0..1) {
      val rejection = outcomes[index].exceptionOrNull()
      if (rejection != null) {
        assertIs<IllegalStateException>(rejection)
      }
    }
    assertEquals(expectedStops(suspendChild.isStarted), suspendChild.stops.load())
    assertEquals(expectedStops(blockingChild.isStarted), blockingChild.stops.load())
  }

  @Test
  fun parentAndChildClosingTogetherStopEachGraphOnce() = raceTest {
    val parent = FakeSuspendGraph(parent = null)
    val child = FakeSuspendGraph(parent.lifecycle)
    runSuspending { child.start() }

    raceSuspending<Unit>({ parent.close() }, { child.close() }, { parent.close() })

    assertEquals(1, parent.stops.load())
    assertEquals(1, child.stops.load())
    assertTrue(parent.lifecycle.takeChildren().isEmpty())
  }

  /**
   * The closer's job is cancelled while it closes. Cleanup that started has to finish, for the
   * graph and for its children.
   */
  @Test
  fun cancellingTheCloserDoesNotStopCleanupPartway() = raceTest {
    val parent = FakeSuspendGraph(parent = null)
    val child = FakeSuspendGraph(parent.lifecycle)
    runSuspending { child.start() }
    val job = Job()

    val outcomes =
      raceSuspending<Result<Unit>?>(
        { catchingSuspending { withContext(job) { parent.close() } } },
        {
          job.cancel()
          null
        },
      )

    // Cancelling the caller is the only reason close() may fail here.
    val failure = outcomes[0]!!.exceptionOrNull()
    if (failure != null) {
      assertIs<CancellationException>(failure)
    }

    // The cancellation can land before close() starts. A second markClosed() tells which happened.
    val closeStarted = !parent.lifecycle.markClosed()
    assertEquals(expectedStops(closeStarted), parent.stops.load())
    assertEquals(expectedStops(closeStarted), child.stops.load())
  }
}

private fun expectedStops(hasToStop: Boolean): Int =
  if (hasToStop) {
    1
  } else {
    0
  }

/**
 * A graph extension whose `close()` suspends, reduced to its lifecycle calls.
 * `IrGraphLifecycleGenerator` in the compiler documents the generated code this follows.
 */
@OptIn(ExperimentalAtomicApi::class)
private class FakeSuspendGraph(private val parent: GraphLifecycleState?) : SuspendCloseableGraph {
  val lifecycle = GraphLifecycleState()

  /** How many times this graph ran its close callbacks. */
  val stops = AtomicInt(0)

  /** True once this graph is past the point where its init callbacks run. */
  var isStarted = false
    private set

  /** The generated `metroInit()`. It throws if the parent is closed. */
  suspend fun start() {
    parent?.checkOpen()
    isStarted = true
    if (parent != null) {
      addSuspendCloseableChild(parent, this, lifecycle)
    }
  }

  override suspend fun close() {
    if (lifecycle.markClosed()) {
      try {
        runGraphCleanup {
          closeGraphChildren(lifecycle)

          // A close callback that suspends checks for cancellation, and this stands in for one.
          currentCoroutineContext().ensureActive()
          stops.incrementAndFetch()
        }
      } finally {
        parent?.removeChild(lifecycle)
      }
      lifecycle.throwCloseFailure()
    }
  }
}

/** A graph extension whose `close()` doesn't suspend, registered with a parent whose does. */
@OptIn(ExperimentalAtomicApi::class)
private class FakeBlockingGraph(private val parent: GraphLifecycleState) : AutoCloseable {
  val lifecycle = GraphLifecycleState()
  val stops = AtomicInt(0)
  var isStarted = false
    private set

  fun start() {
    parent.checkOpen()
    isStarted = true
    parent.addCloseableChild(this, lifecycle)
  }

  override fun close() {
    if (lifecycle.markClosed()) {
      try {
        lifecycle.closeChildren()
        stops.incrementAndFetch()
      } finally {
        parent.removeChild(lifecycle)
      }
      lifecycle.throwCloseFailure()
    }
  }
}
