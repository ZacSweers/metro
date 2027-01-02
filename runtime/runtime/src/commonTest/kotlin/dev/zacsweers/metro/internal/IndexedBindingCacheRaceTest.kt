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
import kotlin.test.assertNotSame
import kotlin.test.assertNull
import kotlin.test.assertSame

/**
 * Races readers of [IndexedBindingCache].
 *
 * Each scenario uses a slot through [IndexedBindingCache.get] or through
 * [IndexedBindingCache.provider], never both. The compiler makes the same choice per slot.
 */
@OptIn(ExperimentalAtomicApi::class)
class IndexedBindingCacheRaceTest {
  @Test
  fun racingReadsOfOneSlotShareOneValue() = raceTest {
    val dispatcher = CountingDispatcher(slots = 1) { Any() }
    val cache = IndexedBindingCache(dispatcher, size = 1)

    val values = race(3) { cache.get<Any>(0) }

    assertEquals(1, dispatcher.dispatches(0))
    for (value in values) {
      assertSame(values[0], value)
    }
  }

  @Test
  fun differentSlotsInitializeIndependently() = raceTest {
    val dispatcher = CountingDispatcher(slots = 2) { Any() }
    val cache = IndexedBindingCache(dispatcher, size = 2)

    val values = race({ cache.get<Any>(0) }, { cache.get<Any>(1) }, { cache.get<Any>(0) })

    assertSame(values[0], values[2])
    assertNotSame(values[0], values[1])
    assertEquals(1, dispatcher.dispatches(0))
    assertEquals(1, dispatcher.dispatches(1))
  }

  /** Every caller gets the provider that won the slot, and that provider dispatches once. */
  @Test
  fun racingProviderRequestsShareOneProvider() = raceTest {
    val dispatcher = CountingDispatcher(slots = 1) { Any() }
    val cache = IndexedBindingCache(dispatcher, size = 1)

    val results =
      race(3) {
        val provider = cache.provider<Any>(0)
        provider to provider()
      }

    assertEquals(1, dispatcher.dispatches(0))
    for (result in results) {
      assertSame(results[0].first, result.first)
      assertSame(results[0].second, result.second)
    }
  }

  /** A cached null looks different from an empty slot, so it isn't dispatched again. */
  @Test
  fun cachedNullIsDispatchedOnce() = raceTest {
    val dispatcher = CountingDispatcher(slots = 1) { null }
    val cache = IndexedBindingCache(dispatcher, size = 1)

    val values = race(3) { cache.get<Any?>(0) }

    for (value in values) {
      assertNull(value)
    }
    assertNull(cache.get<Any?>(0))
    assertEquals(1, dispatcher.dispatches(0))
  }

  /** A failed dispatch leaves the guard in the slot, and the next reader retries with it. */
  @Test
  fun failedDispatchLeavesTheSlotForARetry() = raceTest {
    val instance = Any()
    val dispatcher =
      CountingDispatcher(slots = 1) { attempt ->
        // The slot's guard runs one attempt at a time, so only the first one fails.
        if (attempt == 1) {
          throw IllegalStateException("The first dispatch fails")
        }
        instance
      }
    val cache = IndexedBindingCache(dispatcher, size = 1)

    val outcomes = race(3) { catching { cache.get<Any>(0) } }

    val failures = outcomes.mapNotNull { it.exceptionOrNull() }
    assertEquals(listOf("The first dispatch fails"), failures.map { it.message })
    assertIs<IllegalStateException>(failures.single())
    for (outcome in outcomes.filter { it.isSuccess }) {
      assertSame(instance, outcome.getOrNull())
    }
    assertSame(instance, cache.get<Any>(0))
    assertEquals(2, dispatcher.dispatches(0))
  }

  /**
   * A binding can read its own slot while it initializes. The nested read publishes the value, and
   * the outer one has to return that same instance.
   */
  @Test
  fun recursiveReadStaysOnTheOwningThread() = raceTest {
    val instance = Any()
    lateinit var cache: IndexedBindingCache
    val dispatcher =
      CountingDispatcher(slots = 1) { attempt ->
        if (attempt == 1) {
          cache.get<Any>(0)
        }
        instance
      }
    cache = IndexedBindingCache(dispatcher, size = 1)

    val values = race(2) { cache.get<Any>(0) }

    // The outer dispatch and its nested read are the only two. A second thread never starts one.
    assertEquals(2, dispatcher.dispatches(0))
    for (value in values) {
      assertSame(instance, value)
    }
  }
}

/**
 * Counts the dispatches of each binding ID. [create] gets the number of the attempt it's serving,
 * starting at 1.
 */
@OptIn(ExperimentalAtomicApi::class)
private class CountingDispatcher(slots: Int, private val create: (attempt: Int) -> Any?) :
  SwitchingProvider {
  private val counts = List(slots) { AtomicInt(0) }

  override fun invoke(id: Int): Any? = create(counts[id].incrementAndFetch())

  fun dispatches(id: Int): Int = counts[id].load()
}
