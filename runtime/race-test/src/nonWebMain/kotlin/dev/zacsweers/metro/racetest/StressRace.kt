// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.racetest

import kotlin.concurrent.atomics.AtomicInt
import kotlin.concurrent.atomics.incrementAndFetch
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Repeats [scenario] with its racers on real threads.
 *
 * Native uses this for every run. JVM uses it outside `jvmLincheckTest`. Overlap is down to timing
 * here, so a pass shows less than a Lincheck pass does.
 *
 * A race that hasn't finished after [stuckTimeout] fails the test. Nothing here can detect a
 * deadlock or a lost wakeup the way Lincheck does, and without the deadline one would hang the
 * whole test task.
 */
fun stressRaceTest(
  iterations: Int,
  stuckTimeout: Duration = STUCK_RACE_TIMEOUT,
  scenario: RaceScope.() -> Unit,
) {
  require(iterations > 0) { "A stress run needs at least one iteration, but got $iterations." }

  val scope = StressRaceScope(stuckTimeout)
  repeat(iterations) { scope.scenario() }
}

/** A race takes microseconds. This only has to outlast a badly overloaded CI machine. */
private val STUCK_RACE_TIMEOUT = 60.seconds

private class StressRaceScope(private val stuckTimeout: Duration) : RaceScope() {
  /**
   * Racers run here and not as children of the coroutine that waits for them. A parent waits for
   * its children, so a stuck racer would keep [raceSuspending] from ever returning.
   */
  private val racerScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

  override fun <T> race(racers: List<() -> T>): List<T> =
    raceSuspending(racers.map { racer -> suspend { racer() } })

  override fun <T> raceSuspending(racers: List<suspend () -> T>): List<T> {
    val gate = CompletableDeferred<Unit>()
    val started = AtomicInt(0)
    val outcomes = racers.map { racer ->
      racerScope.async {
        gate.await()
        awaitOtherRacers(started, racers.size)
        catchingSuspending(racer)
      }
    }

    gate.complete(Unit)
    val finished = runBlocking { withTimeoutOrNull(stuckTimeout) { outcomes.awaitAll() } }
    if (finished == null) {
      // The stuck racers stay where they are. A thread that's blocked can't be cancelled.
      throw AssertionError(
        "The racers were still running after $stuckTimeout. One of them is probably deadlocked " +
          "or waiting for a wakeup that never came.",
      )
    }

    return finished.valuesOrThrow()
  }
}

/**
 * Spins until every racer holds a thread, so they enter their blocks together. The spin is bounded
 * because a pool smaller than the racer count can never run them all at once.
 */
private fun awaitOtherRacers(started: AtomicInt, racerCount: Int) {
  started.incrementAndFetch()
  var spins = 0
  while (started.load() < racerCount && spins < MAX_START_SPINS) {
    spins++
  }
}

private const val MAX_START_SPINS = 10_000
