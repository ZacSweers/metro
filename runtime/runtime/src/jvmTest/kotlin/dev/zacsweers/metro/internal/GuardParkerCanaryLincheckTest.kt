// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.internal

import dev.zacsweers.metro.racetest.lincheckRaceTest
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.atomics.AtomicLong
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import org.jetbrains.lincheck.LincheckAssertionError

/**
 * Seeded bugs that Lincheck has to find in this module's own code.
 *
 * `GuardParkerRaceTest` and `SingleCheckSwitchingProviderRaceTest` pass when Lincheck finds no bad
 * schedule. These show that it does reach the schedules those tests depend on.
 */
@OptIn(ExperimentalAtomicApi::class)
class GuardParkerCanaryLincheckTest {
  /** Without the wakeup, a thread that parked behind the guard's owner sleeps forever. */
  @Test
  fun `a parker that never signals strands a waiter`() {
    assertFailsWith<LincheckAssertionError> {
      lincheckRaceTest {
        val parker =
          object : MonitorGuardParker() {
            override fun signalAll() {}
          }
        val owner = AtomicLong(0)
        var entries = 0

        race(2) { parker.withGuard(owner, testThreadId()) { entries++ } }

        assertEquals(2, entries)
      }
    }
  }

  /** `SingleCheckSwitchingProvider` doesn't lock, and Lincheck has to see the double dispatch. */
  @Test
  fun `racing first reads of a single check provider can dispatch twice`() {
    assertFailsWith<LincheckAssertionError> {
      lincheckRaceTest {
        val dispatches = AtomicInteger(0)
        val dispatcher = SwitchingProvider {
          dispatches.incrementAndGet()
          Any()
        }
        val provider = SingleCheckSwitchingProvider.provider<Any>(dispatcher, 0)

        race(2) { provider() }

        assertEquals(1, dispatches.get())
      }
    }
  }
}
