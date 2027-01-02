// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.internal

import dev.zacsweers.metro.Provider
import dev.zacsweers.metro.racetest.catching
import dev.zacsweers.metro.racetest.raceTest
import kotlin.concurrent.atomics.AtomicInt
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.concurrent.atomics.incrementAndFetch
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotSame
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * Races readers of [DoubleCheck] and [DoubleCheckSwitchingProvider].
 *
 * `jvmLincheckTest` model-checks these scenarios. The other test tasks run them as stress tests on
 * real threads. On native that goes through the parking init guard.
 */
@OptIn(ExperimentalAtomicApi::class)
class DoubleCheckRaceTest {
  @Test
  fun racingReadersShareOneInstance() = raceTest {
    val provisions = AtomicInt(0)
    val delegate = Provider {
      provisions.incrementAndFetch()
      Any()
    }
    val lazy = DoubleCheck.lazy(delegate)

    val values = race(3) { lazy.value }

    assertEquals(1, provisions.load())
    for (value in values) {
      assertSame(values[0], value)
    }
  }

  /** [DoubleCheck.lazy] reuses a [DoubleCheck] provider, so both views read one cache. */
  @Test
  fun providerAndLazyViewsShareOneValue() = raceTest {
    val provisions = AtomicInt(0)
    val delegate = Provider {
      provisions.incrementAndFetch()
      Any()
    }
    val provider = DoubleCheck.provider(delegate)
    val lazy = DoubleCheck.lazy(provider)

    val values = race({ provider() }, { lazy.value }, { provider() })

    assertEquals(1, provisions.load())
    for (value in values) {
      assertSame(values[0], value)
    }
  }

  /** A failed provision isn't cached. It has to release the guard so a waiter can retry. */
  @Test
  fun failedProvisionReleasesTheGuardForARetry() = raceTest {
    val attempts = AtomicInt(0)
    val instance = Any()
    val delegate =
      Provider<Any> {
        // The guard runs one attempt at a time, so only the first one fails.
        if (attempts.incrementAndFetch() == 1) {
          throw IllegalStateException("The first provision fails")
        }
        instance
      }
    val lazy = DoubleCheck.lazy(delegate)

    val outcomes = race(3) { catching { lazy.value } }

    val failures = outcomes.mapNotNull { it.exceptionOrNull() }
    assertEquals(listOf("The first provision fails"), failures.map { it.message })
    assertIs<IllegalStateException>(failures.single())
    for (outcome in outcomes.filter { it.isSuccess }) {
      assertSame(instance, outcome.getOrNull())
    }
    assertSame(instance, lazy.value)
    assertEquals(2, attempts.load())
  }

  @Test
  fun isInitializedOnlyAfterTheDelegateReturns() = raceTest {
    val provisions = AtomicInt(0)
    val delegate = Provider {
      provisions.incrementAndFetch()
      Any()
    }
    val lazy = DoubleCheck.lazy(delegate)

    race<Unit>(
      { lazy.value },
      {
        if (lazy.isInitialized()) {
          assertEquals(1, provisions.load())
        }
      },
    )

    assertTrue(lazy.isInitialized())
  }

  @Test
  fun switchingProvidersCacheEachIdSeparately() = raceTest {
    val dispatches = List(2) { AtomicInt(0) }
    val dispatcher = SwitchingProvider { id ->
      dispatches[id].incrementAndFetch()
      Any()
    }
    val first = DoubleCheck.switchingProvider<Any>(dispatcher, 0)
    val second = DoubleCheck.switchingProvider<Any>(dispatcher, 1)

    val values = race({ first() }, { first() }, { second() })

    assertSame(values[0], values[1])
    assertNotSame(values[0], values[2])
    assertEquals(1, dispatches[0].load())
    assertEquals(1, dispatches[1].load())
  }

  /**
   * A provider can ask for its own binding while it initializes, like a dependency cycle broken by
   * a provider. The guard lets that nested read through on the owning thread only.
   */
  @Test
  fun recursiveProvisionStaysOnTheOwningThread() = raceTest {
    val provisions = AtomicInt(0)
    val instance = Any()
    lateinit var lazy: Lazy<Any>
    val delegate =
      Provider<Any> {
        if (provisions.incrementAndFetch() == 1) {
          lazy.value
        }
        instance
      }
    lazy = DoubleCheck.lazy(delegate)

    val values = race(2) { lazy.value }

    // The outer provision and its nested read are the only two. A second thread never starts one.
    assertEquals(2, provisions.load())
    for (value in values) {
      assertSame(instance, value)
    }
  }
}
