// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
@file:OptIn(ExperimentalMetroCoroutinesApi::class)

package dev.zacsweers.metro.internal

import dev.zacsweers.metro.ExperimentalMetroCoroutinesApi
import dev.zacsweers.metro.racetest.catchingSuspending
import dev.zacsweers.metro.racetest.raceTest
import kotlin.concurrent.atomics.AtomicInt
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.concurrent.atomics.incrementAndFetch
import kotlin.coroutines.cancellation.CancellationException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotSame
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import kotlinx.coroutines.Job
import kotlinx.coroutines.withContext

/**
 * Races readers of [SuspendIndexedBindingCache].
 *
 * Each scenario uses a slot through [SuspendIndexedBindingCache.get] or through
 * [SuspendIndexedBindingCache.provider], never both. The compiler makes the same choice per slot.
 */
@OptIn(ExperimentalAtomicApi::class)
class SuspendIndexedBindingCacheRaceTest {
  /**
   * The winner replaces the slot's temporary provider with the value. A reader that loaded that
   * provider just before still gets the same value from it.
   */
  @Test
  fun racingReadsOfOneSlotShareOneValue() = raceTest {
    val dispatcher = CountingSuspendDispatcher(slots = 1) { Any() }
    val cache = SuspendIndexedBindingCache(dispatcher, size = 1)

    val values = raceSuspending(3) { cache.get<Any>(0) }

    assertEquals(1, dispatcher.dispatches(0))
    for (value in values) {
      assertSame(values[0], value)
    }
    assertSame(values[0], runSuspending { cache.get<Any>(0) })
  }

  @Test
  fun differentSlotsInitializeIndependently() = raceTest {
    val dispatcher = CountingSuspendDispatcher(slots = 2) { Any() }
    val cache = SuspendIndexedBindingCache(dispatcher, size = 2)

    val values = raceSuspending({ cache.get<Any>(0) }, { cache.get<Any>(1) }, { cache.get<Any>(0) })

    assertSame(values[0], values[2])
    assertNotSame(values[0], values[1])
    assertEquals(1, dispatcher.dispatches(0))
    assertEquals(1, dispatcher.dispatches(1))
  }

  /** Every caller gets the provider that won the slot, and that provider dispatches once. */
  @Test
  fun racingProviderRequestsShareOneProvider() = raceTest {
    val dispatcher = CountingSuspendDispatcher(slots = 1) { Any() }
    val cache = SuspendIndexedBindingCache(dispatcher, size = 1)

    val results =
      raceSuspending(3) {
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
    val dispatcher = CountingSuspendDispatcher(slots = 1) { null }
    val cache = SuspendIndexedBindingCache(dispatcher, size = 1)

    val values = raceSuspending(3) { cache.get<Any?>(0) }

    for (value in values) {
      assertNull(value)
    }
    assertNull(runSuspending { cache.get<Any?>(0) })
    assertEquals(1, dispatcher.dispatches(0))
  }

  /** A failed dispatch leaves the temporary provider in the slot, and the next reader retries. */
  @Test
  fun failedDispatchLeavesTheSlotForARetry() = raceTest {
    val instance = Any()
    val dispatcher =
      CountingSuspendDispatcher(slots = 1) { attempt ->
        // The slot's mutex runs one attempt at a time, so only the first one fails.
        if (attempt == 1) {
          throw IllegalStateException("The first dispatch fails")
        }
        instance
      }
    val cache = SuspendIndexedBindingCache(dispatcher, size = 1)

    val outcomes = raceSuspending(3) { catchingSuspending { cache.get<Any>(0) } }

    val failures = outcomes.mapNotNull { it.exceptionOrNull() }
    assertEquals(listOf("The first dispatch fails"), failures.map { it.message })
    assertIs<IllegalStateException>(failures.single())
    for (outcome in outcomes.filter { it.isSuccess }) {
      assertSame(instance, outcome.getOrNull())
    }
    assertSame(instance, runSuspending { cache.get<Any>(0) })
    assertEquals(2, dispatcher.dispatches(0))
  }

  /**
   * One reader's job is cancelled while it waits for the slot or fills it. A cancelled dispatch
   * isn't cached, and the slot has to stay usable for the readers that follow.
   */
  @Test
  fun cancelledReaderLeavesTheSlotUsable() = raceTest {
    val dispatcher = CountingSuspendDispatcher(slots = 1) { Any() }
    val cache = SuspendIndexedBindingCache(dispatcher, size = 1)
    val job = Job()

    val outcomes =
      raceSuspending<Result<Any>?>(
        { catchingSuspending { withContext(job) { cache.get<Any>(0) } } },
        { catchingSuspending { cache.get<Any>(0) } },
        {
          job.cancel()
          null
        },
      )

    val cancellable = outcomes[0]!!
    val cancellation = cancellable.exceptionOrNull()
    if (cancellation != null) {
      assertIs<CancellationException>(cancellation)
    }

    // The reader that nobody cancelled always gets the value, and so does everyone after it.
    val value = outcomes[1]!!.getOrThrow()
    if (cancellable.isSuccess) {
      assertSame(value, cancellable.getOrNull())
    }
    assertSame(value, runSuspending { cache.get<Any>(0) })
    assertTrue(dispatcher.dispatches(0) in 1..2, "Dispatched ${dispatcher.dispatches(0)} times")
  }
}

/**
 * Counts the dispatches of each binding ID. [create] gets the number of the attempt it's serving,
 * starting at 1.
 */
@OptIn(ExperimentalAtomicApi::class)
private class CountingSuspendDispatcher(slots: Int, private val create: (attempt: Int) -> Any?) :
  SuspendSwitchingProvider {
  private val counts = List(slots) { AtomicInt(0) }

  override suspend fun invoke(id: Int): Any? = create(counts[id].incrementAndFetch())

  fun dispatches(id: Int): Int = counts[id].load()
}
