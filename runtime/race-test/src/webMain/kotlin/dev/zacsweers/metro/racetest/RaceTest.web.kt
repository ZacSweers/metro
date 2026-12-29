// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.racetest

import kotlin.coroutines.Continuation
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine

/**
 * Web has one thread, so nothing can overlap. Each pass runs the racers one after another. Between
 * them the passes cover every order of two or three racers, which checks that the scenario holds
 * whichever racer goes first.
 */
actual fun raceTest(stressIterations: Int, scenario: RaceScope.() -> Unit) {
  repeat(SEQUENTIAL_PASSES) { pass -> SequentialRaceScope(pass).scenario() }
}

/**
 * Enough passes to run two or three racers in every order. Larger races get six of their orders.
 */
private const val SEQUENTIAL_PASSES = 6

private class SequentialRaceScope(private val pass: Int) : RaceScope() {
  override fun <T> race(racers: List<() -> T>): List<T> {
    val outcomes = arrayOfNulls<Result<T>>(racers.size)
    for (step in racers.indices) {
      val index = racerAt(step, racers.size)
      outcomes[index] = catching(racers[index])
    }

    return outcomes.map { it!! }.valuesOrThrow()
  }

  /**
   * Picks the racer for [step]. Each pair of passes starts one racer later. The second pass of a
   * pair runs the same rotation backwards.
   */
  private fun racerAt(step: Int, racerCount: Int): Int {
    val rotated = (step + pass / 2) % racerCount
    val isBackwards = pass % 2 == 1
    return if (isBackwards) {
      racerCount - 1 - rotated
    } else {
      rotated
    }
  }

  override fun <T> raceSuspending(racers: List<suspend () -> T>): List<T> =
    race(racers.map { racer -> { runToCompletion(racer) } })
}

/**
 * Runs [block] on the calling thread. Racers run one at a time here, so a block that suspends has
 * nothing left to resume it.
 */
private fun <T> runToCompletion(block: suspend () -> T): T {
  val completion = CapturingContinuation<T>()
  block.startCoroutine(completion)

  val result = completion.result
  checkNotNull(result) { "A racer suspended, and web has no other thread to resume it." }
  return result.getOrThrow()
}

private class CapturingContinuation<T> : Continuation<T> {
  var result: Result<T>? = null

  override val context: CoroutineContext
    get() = EmptyCoroutineContext

  override fun resumeWith(result: Result<T>) {
    this.result = result
  }
}
