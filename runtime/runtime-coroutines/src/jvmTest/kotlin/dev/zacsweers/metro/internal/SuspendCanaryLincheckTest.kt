// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
@file:OptIn(ExperimentalMetroCoroutinesApi::class)

package dev.zacsweers.metro.internal

import dev.zacsweers.metro.ExperimentalMetroCoroutinesApi
import dev.zacsweers.metro.SuspendProvider
import dev.zacsweers.metro.racetest.catchingSuspending
import dev.zacsweers.metro.racetest.expectLincheckFailure
import dev.zacsweers.metro.suspendLazy
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.cancellation.CancellationException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlinx.coroutines.Job
import kotlinx.coroutines.withContext

/**
 * Schedules that Lincheck has to reach in this module's own code.
 *
 * The race tests allow these outcomes and pass whether or not they happen. Each test here asserts
 * that the outcome can't happen, and expects Lincheck to prove otherwise.
 */
class SuspendCanaryLincheckTest {
  @Test
  fun `publication mode initializers can overlap`() {
    expectLincheckFailure(INITIALIZED_TWICE) {
      val initializations = AtomicInteger(0)
      val lazy =
        suspendLazy(LazyThreadSafetyMode.PUBLICATION) {
          initializations.incrementAndGet()
          Any()
        }

      raceSuspending(2) { lazy.await() }

      assertEquals(1, initializations.get())
    }
  }

  /**
   * The cancellation has to land while the cancelled caller is the one initializing. The scenario
   * only reports a second initialization under [RETRIED_AFTER_CANCELLATION] when the first caller
   * really was cancelled, so a retry with any other cause fails this test.
   */
  @Test
  fun `a cancelled initialization is retried by the next caller`() {
    expectLincheckFailure(RETRIED_AFTER_CANCELLATION) {
      val initializations = AtomicInteger(0)
      val delegate = SuspendProvider {
        initializations.incrementAndGet()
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

      val cancellation = outcomes[0]!!.exceptionOrNull()
      if (cancellation != null) {
        assertIs<CancellationException>(cancellation)
      }
      assertTrue(outcomes[1]!!.isSuccess)

      val wasCancelled = cancellation != null
      val message =
        if (wasCancelled) {
          RETRIED_AFTER_CANCELLATION
        } else {
          "initialized twice without a cancellation"
        }
      assertEquals(1, initializations.get(), message)
    }
  }
}

/** Marks the second initialization that follows a cancelled first one. */
private const val RETRIED_AFTER_CANCELLATION = "a cancelled initialization was retried"

/** The message of `assertEquals(1, initializations.get())` when a second initializer ran. */
private const val INITIALIZED_TWICE = "expected:<1> but was:<2>"
