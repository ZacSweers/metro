// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.racetest

import kotlin.concurrent.atomics.AtomicInt
import kotlin.concurrent.atomics.incrementAndFetch
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking

/**
 * Repeats [scenario] with its racers on real threads.
 *
 * Native uses this for every run. JVM uses it outside `jvmLincheckTest`. Overlap is down to timing
 * here, so a pass shows less than a Lincheck pass does.
 */
fun stressRaceTest(iterations: Int, scenario: RaceScope.() -> Unit) {
  val scope = StressRaceScope()
  repeat(iterations) { scope.scenario() }
}

private class StressRaceScope : RaceScope() {
  override fun <T> race(racers: List<() -> T>): List<T> =
    raceSuspending(racers.map { racer -> suspend { racer() } })

  override fun <T> raceSuspending(racers: List<suspend () -> T>): List<T> = runBlocking {
    val gate = CompletableDeferred<Unit>()
    val started = AtomicInt(0)
    val outcomes = racers.map { racer ->
      async(Dispatchers.Default) {
        gate.await()
        awaitOtherRacers(started, racers.size)
        catchingSuspending(racer)
      }
    }

    gate.complete(Unit)
    outcomes.awaitAll().valuesOrThrow()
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
