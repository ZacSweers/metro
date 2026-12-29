// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.racetest

import kotlin.concurrent.atomics.AtomicInt
import kotlin.concurrent.atomics.incrementAndFetch
import kotlin.test.Test
import kotlin.test.assertEquals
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
    expectLincheckFailure {
      var counter = 0
      race(2) { counter++ }
      assertEquals(2, counter)
    }
  }

  @Test
  fun `a lost update between suspending racers is reported`() {
    expectLincheckFailure {
      var counter = 0
      raceSuspending(2) { counter++ }
      assertEquals(2, counter)
    }
  }

  @Test
  fun `a lost update around a mutex is reported`() {
    expectLincheckFailure {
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
    expectLincheckFailure {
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
    expectLincheckFailure {
      var published = false
      race({ published = true }, { check(!published) { "saw the other racer's write" } })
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
    expectLincheckFailure {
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
      assertFalse(isStranded)
    }
  }
}
