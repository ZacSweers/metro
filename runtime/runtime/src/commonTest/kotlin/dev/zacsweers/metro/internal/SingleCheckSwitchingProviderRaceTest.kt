// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.internal

import dev.zacsweers.metro.racetest.raceTest
import kotlin.concurrent.atomics.AtomicInt
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.concurrent.atomics.incrementAndFetch
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * Races first reads of [SingleCheckSwitchingProvider].
 *
 * It doesn't lock, so racing first reads can each dispatch. These scenarios check what it still
 * promises in that case.
 */
@OptIn(ExperimentalAtomicApi::class)
class SingleCheckSwitchingProviderRaceTest {
  @Test
  fun racingReadsOnlyReturnDispatchedInstances() = raceTest {
    val dispatches = AtomicInt(0)
    val dispatcher = SwitchingProvider { Dispatched(dispatches.incrementAndFetch()) }
    val provider = SingleCheckSwitchingProvider.provider<Any>(dispatcher, 0)

    val values = race(3) { provider() }

    // A reader that finds the dispatcher already cleared must read the published instance. The
    // uninitialized marker never escapes.
    for (value in values) {
      assertTrue(value is Dispatched, "Read $value")
    }

    // Each dispatching reader returns its own instance. The others return one of those.
    val dispatchCount = dispatches.load()
    assertTrue(dispatchCount in 1..values.size, "Dispatched $dispatchCount times")
    assertEquals(dispatchCount, values.map { (it as Dispatched).order }.toSet().size)
  }

  @Test
  fun readsAfterTheRaceSettleOnOneInstance() = raceTest {
    val dispatches = AtomicInt(0)
    val dispatcher = SwitchingProvider { Dispatched(dispatches.incrementAndFetch()) }
    val provider = SingleCheckSwitchingProvider.provider<Any>(dispatcher, 0)

    val values = race(2) { provider() }
    val dispatchCount = dispatches.load()

    val settled = provider()
    assertSame(settled, provider())
    assertTrue(values.any { it === settled }, "Settled on an instance no racer returned")
    assertEquals(dispatchCount, dispatches.load())
  }
}

/** An instance from the dispatcher. [order] is the number of the dispatch that created it. */
private class Dispatched(val order: Int)
