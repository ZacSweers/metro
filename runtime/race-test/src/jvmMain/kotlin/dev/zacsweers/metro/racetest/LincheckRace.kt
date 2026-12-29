// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.racetest

import kotlin.concurrent.thread
import kotlin.coroutines.Continuation
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine
import kotlin.reflect.KClass
import org.jetbrains.lincheck.Lincheck
import org.jetbrains.lincheck.LincheckSettings

/**
 * How many interleavings Lincheck explores per scenario unless the build or the test overrides it.
 */
const val DEFAULT_LINCHECK_INVOCATIONS: Int = 5_000

/** The `-Pmetro.raceTest.invocations` value that `jvmLincheckTest` passes on, or the default. */
val lincheckInvocations: Int
  get() = Integer.getInteger("metro.raceTest.invocations", DEFAULT_LINCHECK_INVOCATIONS)

/**
 * Model-checks [scenario] with Lincheck, whichever task runs the test.
 *
 * `*LincheckTest` classes call this directly. Use it for a scenario that only means something under
 * a model checker, like one that expects Lincheck to report a seeded race.
 *
 * Lincheck throws `LincheckAssertionError` with the failing schedule when the scenario throws,
 * deadlocks or spins without progress.
 */
fun lincheckRaceTest(invocations: Int = lincheckInvocations, scenario: RaceScope.() -> Unit) {
  Lincheck.runConcurrentTest(invocations) { LincheckRaceScope().scenario() }
}

/** How many random scenarios [lincheckOperationsTest] generates. */
const val DEFAULT_LINCHECK_SCENARIOS: Int = 30

/**
 * Checks the `@Operation` functions of [testClass] for linearizability.
 *
 * Lincheck generates random scenarios that call the operations from [threadCount] threads. It
 * model-checks each scenario. Every result has to match the same calls run one at a time, in some
 * order. Lincheck also cancels suspended `suspend` operations, so a scenario covers cancellation.
 *
 * [testClass] needs a no-argument constructor. Lincheck creates a new instance for every run, and
 * uses the same class for the one-at-a-time runs it compares against.
 */
fun lincheckOperationsTest(
  testClass: KClass<*>,
  threadCount: Int = 3,
  operationCountPerThread: Int = 2,
  configure: LincheckSettings.() -> Unit = {},
) {
  val settings = LincheckSettings {
    modelChecking()
    scenarioGeneration {
      threads = threadCount
      operationsPerThread = operationCountPerThread
      operationsBefore = 1
      operationsAfter = 1
      randomScenarios = DEFAULT_LINCHECK_SCENARIOS
      invocationsPerScenario = lincheckInvocations
    }
    configure()
  }
  Lincheck.runConcurrentTest(settings, testClass)
}

/**
 * Starts each racer with [thread]. Lincheck only schedules threads that the tested block creates
 * itself, so a shared pool like `Dispatchers.Default` would hide the racers from it.
 */
private class LincheckRaceScope : RaceScope() {
  override fun <T> race(racers: List<() -> T>): List<T> {
    val outcomes = arrayOfNulls<Result<T>>(racers.size)
    val threads = racers.mapIndexed { index, racer -> thread { outcomes[index] = catching(racer) } }
    for (thread in threads) {
      thread.join()
    }

    return outcomes.map { it!! }.valuesOrThrow()
  }

  override fun <T> raceSuspending(racers: List<suspend () -> T>): List<T> =
    race(racers.map { racer -> { runSuspending(racer) } })
}

/**
 * Runs [block] on the calling thread and blocks until it completes.
 *
 * The coroutine has no dispatcher. When it suspends, the thread that resumes it runs the rest of
 * it, which is how Lincheck runs its own suspending operations. `runBlocking` would add an event
 * loop and park through `LockSupport`, and both only add noise for the model checker.
 */
private fun <T> runSuspending(block: suspend () -> T): T {
  val completion = BlockingContinuation<T>()
  block.startCoroutine(completion)
  return completion.await()
}

private class BlockingContinuation<T> : Continuation<T> {
  // Lincheck follows monitors and wait/notify. It doesn't look inside java.util.concurrent locks.
  @Suppress("PLATFORM_CLASS_MAPPED_TO_KOTLIN") private val monitor = Object()
  private var result: Result<T>? = null

  override val context: CoroutineContext
    get() = EmptyCoroutineContext

  override fun resumeWith(result: Result<T>) {
    synchronized(monitor) {
      this.result = result
      monitor.notifyAll()
    }
  }

  fun await(): T {
    synchronized(monitor) {
      while (true) {
        val completed = result
        if (completed != null) {
          return completed.getOrThrow()
        }
        monitor.wait()
      }
    }
  }
}
