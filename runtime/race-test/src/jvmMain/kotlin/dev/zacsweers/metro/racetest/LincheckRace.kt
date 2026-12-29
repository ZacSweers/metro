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
import org.jetbrains.lincheck.LincheckAssertionError
import org.jetbrains.lincheck.LincheckSettings
import org.jetbrains.lincheck.datastructures.forClasses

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
  val settings = LincheckSettings { modelChecking { addGuarantee(kotlinAtomicsHelpersAreAtomic) } }
  Lincheck.runConcurrentTest(invocations, settings) { LincheckRaceScope().scenario() }
}

/**
 * Model-checks [scenario] and expects Lincheck to report a schedule that breaks it in the expected
 * way. [expectedFailure] is text from Lincheck's report, like the scenario's assertion message or
 * [LINCHECK_HANG].
 *
 * Canary tests use this to show that Lincheck reaches a seeded bug. A plain
 * `assertFailsWith<LincheckAssertionError>` accepts any failure. That includes an exception that
 * escaped a racer because of a harness bug, and a run that hit Lincheck's wall-clock timeout. The
 * timeout report has no schedule in it, and it usually means the harness itself is stuck.
 */
fun expectLincheckFailure(
  expectedFailure: String,
  invocations: Int = lincheckInvocations,
  scenario: RaceScope.() -> Unit,
) {
  expectReportedFailure(expectedFailure, invocations) { lincheckRaceTest(invocations, scenario) }
}

/**
 * Runs [modelCheck] and expects it to throw a Lincheck report that has a failing schedule and
 * mentions [expectedFailure].
 */
internal fun expectReportedFailure(
  expectedFailure: String,
  invocations: Int,
  modelCheck: () -> Unit,
) {
  val failure =
    try {
      modelCheck()
      null
    } catch (reported: LincheckAssertionError) {
      reported
    }
  if (failure == null) {
    throw AssertionError("Lincheck explored $invocations interleavings without finding the bug.")
  }

  val report = failure.message.orEmpty()
  if (FAILING_SCHEDULE_MARKER !in report) {
    throw AssertionError("Lincheck failed without a schedule that leads to the bug.", failure)
  }
  if (expectedFailure !in report) {
    throw AssertionError("Lincheck's report doesn't mention \"$expectedFailure\".", failure)
  }
}

/** What Lincheck's report says when the racers deadlock or stop making progress. */
const val LINCHECK_HANG: String = "Concurrent test has hung"

/** Lincheck prints this line above the schedule of a failure that its model checker found. */
private const val FAILING_SCHEDULE_MARKER = "The following interleaving leads to the error"

/**
 * Makes Lincheck treat the stdlib helpers for common atomics as single atomic steps.
 *
 * Most calls on a `kotlin.concurrent.atomics` type compile to a direct call on the
 * `java.util.concurrent.atomic` class behind it, and Lincheck can switch threads before those. A
 * few, like `incrementAndFetch`, compile to a call into the Kotlin stdlib that makes the atomic
 * call for them. Lincheck doesn't instrument that part of the stdlib. Without this guarantee it
 * never switches threads right before such a call, and it misses the bugs that need that switch.
 */
private val kotlinAtomicsHelpersAreAtomic = forClasses { className ->
  className.startsWith("kotlin.concurrent.atomics.")
}
  .allMethods()
  .treatAsAtomic()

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
 *
 * A scenario ends with one more operation after the threads finish, which checks the state they
 * left behind. Lincheck leaves that operation out when the class has `suspend` operations. Give
 * such a class a `@Validate` function that reads through [runWithoutSuspending] in its place.
 */
fun lincheckOperationsTest(
  testClass: KClass<*>,
  threadCount: Int = 3,
  operationCountPerThread: Int = 2,
  configure: LincheckSettings.() -> Unit = {},
) {
  val settings = LincheckSettings {
    modelChecking { addGuarantee(kotlinAtomicsHelpersAreAtomic) }
    scenarioGeneration {
      threads = threadCount
      operationsPerThread = operationCountPerThread

      // The classes under test initialize once. An operation ahead of the parallel part would
      // often do that alone, and the threads would then only race reads of a finished value.
      operationsBefore = 0
      operationsAfter = 1
      randomScenarios = DEFAULT_LINCHECK_SCENARIOS
      invocationsPerScenario = lincheckInvocations
    }
    configure()
  }
  Lincheck.runConcurrentTest(settings, testClass)
}

/**
 * Runs [block] on the calling thread and fails if it suspends.
 *
 * This is for a `@Validate` function, which runs once a scenario's operations are done. Nothing is
 * left to resume a coroutine by then. A read that suspends there is waiting on something that an
 * operation left behind, like a mutex that a cancelled caller never released.
 */
fun <T> runWithoutSuspending(block: suspend () -> T): T {
  var outcome: Result<T>? = null
  block.startCoroutine(Continuation(EmptyCoroutineContext) { outcome = it })

  val completed = outcome ?: throw AssertionError("The block suspended, and nothing can resume it.")
  return completed.getOrThrow()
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
    race(racers.map { racer -> { runCoroutineBlocking(racer) } })
}

/**
 * Runs [block] on the calling thread and blocks until it completes.
 *
 * The coroutine has no dispatcher. When it suspends, the thread that resumes it runs the rest of
 * it, which is how Lincheck runs its own suspending operations. `runBlocking` would add an event
 * loop and park through `LockSupport`, and both only add noise for the model checker.
 */
private fun <T> runCoroutineBlocking(block: suspend () -> T): T {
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
