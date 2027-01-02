// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.internal

import dev.zacsweers.metro.racetest.catching
import dev.zacsweers.metro.racetest.raceTest
import kotlin.concurrent.atomics.AtomicLong
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Returns the parker these scenarios run against.
 *
 * JVM returns a new parker made of monitors, which Lincheck can follow. Native returns the pthread
 * parker that every guard in the process shares. Web returns one that never parks.
 */
internal expect fun testGuardParker(): GuardParker

/** Returns an id for the calling thread. It's never 0 and stays the same for the thread. */
internal expect fun testThreadId(): Long

/**
 * Races threads through the park and wake protocol of [GuardParker], which native's
 * [DoubleCheckInitGuard] is built on.
 *
 * The racers count their entries in a plain variable. Two threads inside one guard at the same time
 * lose an update, and a thread that's never woken hangs the race. Under `jvmLincheckTest` the model
 * checker looks for a schedule that does either. On native the same scenarios stress the pthread
 * parker. On web the racers take turns, which still covers nested entry and release.
 */
@OptIn(ExperimentalAtomicApi::class)
class GuardParkerRaceTest {
  /**
   * The smallest contended case. One thread finds the guard taken and parks, and the owner's
   * release has to wake it.
   *
   * A waiter can check the owner, lose the processor, and park after the owner has already left.
   * Two threads with one entry each keep the schedule space small enough for the model checker to
   * reach that window.
   */
  @Test
  fun waiterBehindTheOwnerIsWoken() = raceTest {
    val guard = TestGuard(testGuardParker())
    var entries = 0

    race(2) { guard.guarded { entries++ } }

    assertEquals(2, entries)
    assertEquals(0L, guard.owner.load())
  }

  @Test
  fun guardedSectionsNeverOverlap() = raceTest {
    val guard = TestGuard(testGuardParker())
    var entries = 0

    race(3) { repeat(2) { guard.guarded { entries++ } } }

    assertEquals(6, entries)
    assertEquals(0L, guard.owner.load())
  }

  /**
   * Every guard shares one parker, so releasing one guard wakes the waiters of another. A woken
   * waiter has to recheck its own guard before it goes on.
   */
  @Test
  fun wakeupFromAnotherGuardDoesNotAdmitAWaiter() = raceTest {
    val parker = testGuardParker()
    val contended = TestGuard(parker)
    val other = TestGuard(parker)
    var contendedEntries = 0
    var otherEntries = 0

    race<Unit>(
      { repeat(2) { contended.guarded { contendedEntries++ } } },
      { repeat(2) { contended.guarded { contendedEntries++ } } },
      { repeat(2) { other.guarded { otherEntries++ } } },
    )

    assertEquals(4, contendedEntries)
    assertEquals(2, otherEntries)
  }

  /**
   * Waiters of two guards sleep in the shared parker at the same time. The second racer holds one
   * guard while it waits for the other, like a scoped binding whose provider needs another one.
   *
   * A release has to wake every sleeper. If it woke only one, that one could be waiting for the
   * other guard, and the thread the release was meant for would sleep on.
   */
  @Test
  fun releaseWakesTheWaitersOfEveryGuard() = raceTest {
    val parker = testGuardParker()
    val inner = TestGuard(parker)
    val outer = TestGuard(parker)
    var innerEntries = 0
    var outerEntries = 0

    race<Unit>(
      { inner.guarded { innerEntries++ } },
      {
        outer.guarded {
          outerEntries++
          inner.guarded { innerEntries++ }
        }
      },
      { outer.guarded { outerEntries++ } },
    )

    assertEquals(2, innerEntries)
    assertEquals(2, outerEntries)
  }

  /** A nested entry runs right away on the owning thread, and its exit leaves the guard held. */
  @Test
  fun nestedEntryKeepsTheGuardHeld() = raceTest {
    val guard = TestGuard(testGuardParker())
    var entries = 0

    race(2) {
      guard.guarded {
        entries++
        guard.guarded { entries++ }
        entries++
      }
    }

    assertEquals(6, entries)
    assertEquals(0L, guard.owner.load())
  }

  @Test
  fun throwingBlockReleasesTheGuardAndWakesWaiters() = raceTest {
    val guard = TestGuard(testGuardParker())
    var entries = 0

    val outcomes =
      race(3) { index ->
        catching {
          guard.guarded {
            entries++
            if (index == 0) {
              throw IllegalStateException("The guarded block fails")
            }
          }
        }
      }

    assertEquals("The guarded block fails", outcomes[0].exceptionOrNull()?.message)
    assertTrue(outcomes[1].isSuccess)
    assertTrue(outcomes[2].isSuccess)
    assertEquals(3, entries)
    assertEquals(0L, guard.owner.load())
  }
}

/** One guard. It pairs its own owner word with the parker that its waiters share. */
@OptIn(ExperimentalAtomicApi::class)
private class TestGuard(private val parker: GuardParker) {
  val owner = AtomicLong(0)

  fun <T> guarded(block: () -> T): T = parker.withGuard(owner, testThreadId(), block)
}
