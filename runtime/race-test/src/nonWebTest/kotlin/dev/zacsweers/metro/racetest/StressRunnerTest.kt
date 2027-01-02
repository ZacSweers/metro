// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.racetest

import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertFailsWith
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking

/** Covers what the stress runner does when a scenario can't run or can't finish. */
class StressRunnerTest {
  /** One racer blocks its thread for good, the way a waiter does after a lost wakeup. */
  @Test
  fun racerThatNeverFinishesFailsTheScenario() {
    val release = CompletableDeferred<Unit>()

    val failure =
      assertFailsWith<AssertionError> {
        stressRaceTest(iterations = 1, stuckTimeout = 100.milliseconds) {
          race<Unit>({ runBlocking { release.await() } }, {})
        }
      }

    assertContains(failure.message.orEmpty(), "still running")

    // Unblock the racer's thread so it doesn't outlive the test.
    release.complete(Unit)
  }

  @Test
  fun runWithoutIterationsIsRejected() {
    assertFailsWith<IllegalArgumentException> { stressRaceTest(iterations = 0) {} }
  }
}
