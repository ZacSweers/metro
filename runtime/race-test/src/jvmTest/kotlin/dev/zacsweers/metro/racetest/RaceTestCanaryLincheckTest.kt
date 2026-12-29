// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.racetest

import kotlin.concurrent.atomics.AtomicInt
import kotlin.concurrent.atomics.incrementAndFetch
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Seeded bugs that Lincheck has to report through the DSL.
 *
 * A Lincheck run that schedules nothing passes every scenario. These fail in that case, so a green
 * `jvmLincheckTest` means the model checker was really driving the racers.
 */
class RaceTestCanaryLincheckTest {
  @Test
  fun `a lost update is reported`() {
    expectLincheckFailure(LOST_UPDATE) {
      var counter = 0
      race(2) { counter++ }
      assertEquals(2, counter)
    }
  }

  @Test
  fun `a lost update between suspending racers is reported`() {
    expectLincheckFailure(LOST_UPDATE) {
      var counter = 0
      raceSuspending(2) { counter++ }
      assertEquals(2, counter)
    }
  }

  @Test
  fun `a lost update around a mutex is reported`() {
    expectLincheckFailure(LOST_UPDATE) {
      val mutex = Mutex()
      var counter = 0
      raceSuspending(2) {
        // The read happens outside the lock, so both racers can write the same value.
        val seen = counter
        mutex.withLock { counter = seen + 1 }
      }
      assertEquals(2, counter)
    }
  }

  @Test
  fun `a lock ordering deadlock is reported`() {
    expectLincheckFailure(LINCHECK_HANG) {
      val first = Any()
      val second = Any()
      race(
        { synchronized(first) { synchronized(second) {} } },
        { synchronized(second) { synchronized(first) {} } },
      )
    }
  }

  @Test
  fun `a racer that only fails in one interleaving is reported`() {
    val sawTheWrite = "saw the other racer's write"
    expectLincheckFailure(sawTheWrite) {
      var published = false
      race({ published = true }, { check(!published) { sawTheWrite } })
    }
  }

  /**
   * `incrementAndFetch` on a common atomic compiles to a call into the Kotlin stdlib, which
   * Lincheck doesn't instrument. This lost wakeup only happens when the waiter is preempted right
   * before that call. Lincheck finds it because [lincheckRaceTest] marks those helpers as atomic
   * steps.
   */
  @Test
  fun `a switch right before a stdlib atomics helper is explored`() {
    val stranded = "the waiter parked after the release"
    expectLincheckFailure(stranded) {
      val released = AtomicInt(0)
      val waiters = AtomicInt(0)
      var isParked = false
      var sawWaiter = false

      race<Unit>(
        {
          if (released.load() == 0) {
            waiters.incrementAndFetch()
            isParked = true
          }
        },
        {
          released.store(1)
          sawWaiter = waiters.load() != 0
        },
      )

      val isStranded = isParked && !sawWaiter
      assertFalse(isStranded, stranded)
    }
  }

  /** A canary that fails for a reason it didn't name has to fail its test. */
  @Test
  fun `a failure for another reason is rejected`() {
    val rejection =
      assertFailsWith<AssertionError> {
        expectLincheckFailure("a message that the scenario never produces") {
          var counter = 0
          race(2) { counter++ }
          assertEquals(2, counter)
        }
      }

    assertContains(rejection.message.orEmpty(), "doesn't mention")
  }

  @Test
  fun `a scenario that Lincheck can't break is rejected`() {
    val rejection =
      assertFailsWith<AssertionError> {
        expectLincheckFailure(LOST_UPDATE, invocations = 200) {
          val counter = AtomicInt(0)
          race(2) { counter.incrementAndFetch() }
          assertEquals(2, counter.load())
        }
      }

    assertContains(rejection.message.orEmpty(), "without finding the bug")
  }
}

/** The message of `assertEquals(2, counter)` when one of two increments was lost. */
private const val LOST_UPDATE = "expected:<2> but was:<1>"
