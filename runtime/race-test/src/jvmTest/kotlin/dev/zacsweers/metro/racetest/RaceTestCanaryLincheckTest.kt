// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.racetest

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.jetbrains.lincheck.LincheckAssertionError

/**
 * Seeded bugs that Lincheck has to report through the DSL.
 *
 * A Lincheck run that schedules nothing passes every scenario. These fail in that case, so a green
 * `jvmLincheckTest` means the model checker was really driving the racers.
 */
class RaceTestCanaryLincheckTest {
  @Test
  fun `a lost update is reported`() {
    assertFailsWith<LincheckAssertionError> {
      lincheckRaceTest {
        var counter = 0
        race(2) { counter++ }
        assertEquals(2, counter)
      }
    }
  }

  @Test
  fun `a lost update between suspending racers is reported`() {
    assertFailsWith<LincheckAssertionError> {
      lincheckRaceTest {
        var counter = 0
        raceSuspending(2) { counter++ }
        assertEquals(2, counter)
      }
    }
  }

  @Test
  fun `a lost update around a mutex is reported`() {
    assertFailsWith<LincheckAssertionError> {
      lincheckRaceTest {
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
  }

  @Test
  fun `a lock ordering deadlock is reported`() {
    assertFailsWith<LincheckAssertionError> {
      lincheckRaceTest {
        val first = Any()
        val second = Any()
        race(
          { synchronized(first) { synchronized(second) {} } },
          { synchronized(second) { synchronized(first) {} } },
        )
      }
    }
  }

  @Test
  fun `a racer that only fails in one interleaving is reported`() {
    assertFailsWith<LincheckAssertionError> {
      lincheckRaceTest {
        var published = false
        race({ published = true }, { check(!published) { "saw the other racer's write" } })
      }
    }
  }
}
