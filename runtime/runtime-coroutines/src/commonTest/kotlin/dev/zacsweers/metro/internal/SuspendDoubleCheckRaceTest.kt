// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
@file:OptIn(ExperimentalMetroCoroutinesApi::class)

package dev.zacsweers.metro.internal

import dev.zacsweers.metro.ExperimentalMetroCoroutinesApi
import dev.zacsweers.metro.SuspendLazy
import dev.zacsweers.metro.SuspendProvider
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
import kotlin.test.assertSame
import kotlin.test.assertTrue
import kotlinx.coroutines.Job
import kotlinx.coroutines.withContext

/**
 * Races callers of [SuspendDoubleCheck] and [SuspendDoubleCheckSwitchingProvider].
 *
 * `jvmLincheckTest` model-checks these scenarios, including the coroutine mutex they wait on. The
 * other test tasks run them as stress tests on real threads.
 */
@OptIn(ExperimentalAtomicApi::class)
class SuspendDoubleCheckRaceTest {
  @Test
  fun racingAwaitsShareOneInitialization() = raceTest {
    val initializations = AtomicInt(0)
    val delegate = SuspendProvider {
      initializations.incrementAndFetch()
      Any()
    }
    val lazy = SuspendDoubleCheck.lazy(delegate)

    val values = raceSuspending(3) { lazy.await() }

    assertEquals(1, initializations.load())
    for (value in values) {
      assertSame(values[0], value)
    }
  }

  /** [SuspendDoubleCheck.lazy] reuses a memoizing provider, so both views read one cache. */
  @Test
  fun providerAndLazyViewsShareOneValue() = raceTest {
    val initializations = AtomicInt(0)
    val delegate = SuspendProvider {
      initializations.incrementAndFetch()
      Any()
    }
    val provider = SuspendDoubleCheck.provider(delegate)
    val lazy = SuspendDoubleCheck.lazy(provider)

    val values = raceSuspending({ provider() }, { lazy.await() }, { provider() })

    assertEquals(1, initializations.load())
    for (value in values) {
      assertSame(values[0], value)
    }
  }

  /** A failed initialization isn't cached. It has to unlock the mutex so a waiter can retry. */
  @Test
  fun failedInitializationIsNotCached() = raceTest {
    val attempts = AtomicInt(0)
    val instance = Any()
    val delegate =
      SuspendProvider<Any> {
        // The mutex runs one attempt at a time, so only the first one fails.
        if (attempts.incrementAndFetch() == 1) {
          throw IllegalStateException("The first initialization fails")
        }
        instance
      }
    val lazy = SuspendDoubleCheck.lazy(delegate)

    val outcomes = raceSuspending(3) { catchingSuspending { lazy.await() } }

    val failures = outcomes.mapNotNull { it.exceptionOrNull() }
    assertEquals(listOf("The first initialization fails"), failures.map { it.message })
    assertIs<IllegalStateException>(failures.single())
    for (outcome in outcomes.filter { it.isSuccess }) {
      assertSame(instance, outcome.getOrNull())
    }
    assertEquals(2, attempts.load())
  }

  @Test
  fun isInitializedOnlyAfterTheDelegateReturns() = raceTest {
    val initializations = AtomicInt(0)
    val delegate = SuspendProvider {
      initializations.incrementAndFetch()
      Any()
    }
    val lazy = SuspendDoubleCheck.lazy(delegate)

    raceSuspending<Unit>(
      { lazy.await() },
      {
        if (lazy.isInitialized()) {
          assertEquals(1, initializations.load())
        }
      },
    )

    assertTrue(lazy.isInitialized())
  }

  /** Bindings that share a dispatcher still get a mutex each. */
  @Test
  fun switchingProvidersInitializeEachIdOnce() = raceTest {
    val dispatches = List(2) { AtomicInt(0) }
    val dispatcher = SuspendSwitchingProvider { id ->
      dispatches[id].incrementAndFetch()
      Any()
    }
    val first = SuspendDoubleCheck.switchingProvider<Any>(dispatcher, 0)
    val second = SuspendDoubleCheck.switchingProvider<Any>(dispatcher, 1)

    val values = raceSuspending({ first() }, { first() }, { second() })

    assertSame(values[0], values[1])
    assertNotSame(values[0], values[2])
    assertEquals(1, dispatches[0].load())
    assertEquals(1, dispatches[1].load())
  }

  /**
   * An initializer that asks for its own value fails fast. A caller outside that initialization
   * isn't part of the cycle, so it waits its turn and then initializes the value.
   */
  @Test
  fun recursiveRequestFailsWhileAnotherCallerStillWaits() = raceTest {
    val attempts = AtomicInt(0)
    val instance = Any()
    lateinit var lazy: SuspendLazy<Any>
    val delegate =
      SuspendProvider<Any> {
        if (attempts.incrementAndFetch() == 1) {
          lazy.await()
        }
        instance
      }
    lazy = SuspendDoubleCheck.lazy(delegate)

    val outcomes = raceSuspending(2) { catchingSuspending { lazy.await() } }

    val failures = outcomes.mapNotNull { it.exceptionOrNull() }
    assertEquals(1, failures.size)
    assertIs<IllegalStateException>(failures.single())
    assertSame(instance, outcomes.single { it.isSuccess }.getOrNull())
    assertEquals(2, attempts.load())
  }

  /**
   * One caller's job is cancelled while it waits for the mutex or initializes. A cancelled
   * initialization isn't cached, and the mutex has to be free for the callers that follow.
   */
  @Test
  fun cancelledCallerLeavesTheValueUsable() = raceTest {
    val initializations = AtomicInt(0)
    val delegate = SuspendProvider {
      initializations.incrementAndFetch()
      Any()
    }
    val lazy = SuspendDoubleCheck.lazy(delegate)
    val job = Job()

    val outcomes =
      raceSuspending<Result<Any>?>(
        { catchingSuspending { withContext(job) { lazy.await() } } },
        { catchingSuspending { lazy.await() } },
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

    // The caller that nobody cancelled always gets the value, and so does everyone after it.
    val value = outcomes[1]!!.getOrThrow()
    if (cancellable.isSuccess) {
      assertSame(value, cancellable.getOrNull())
    }
    assertSame(value, runSuspending { lazy.await() })
    assertTrue(initializations.load() in 1..2, "Initialized ${initializations.load()} times")
  }
}
