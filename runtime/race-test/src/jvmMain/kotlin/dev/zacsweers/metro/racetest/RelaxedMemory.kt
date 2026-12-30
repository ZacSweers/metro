// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.racetest

import kotlin.concurrent.thread
import kotlin.coroutines.Continuation
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.intrinsics.COROUTINE_SUSPENDED
import kotlin.coroutines.intrinsics.startCoroutineUninterceptedOrReturn
import org.jetbrains.lincheck.Lincheck
import org.jetbrains.lincheck.LincheckSettings

/**
 * Model-checks [scenario] under Lincheck's model of the Java memory model.
 *
 * [lincheckRaceTest] assumes sequential consistency, where a read always sees the latest write,
 * whichever thread made it. A field that lost its `@Volatile` still passes there. Under this model
 * a read of a plain field can also see an older write. An object that's published through a plain
 * field can show up before the values of its own fields do.
 *
 * Use this to pin a `@Volatile` field. Have racers read the object behind that field, then read a
 * plain `var` of the object. Without the `@Volatile`, one of them can see the `var` unset.
 *
 * Lincheck 4.0 has a bug under this model that a scenario has to work around. It breaks on some
 * objects that library code allocates, like a boxed `Result`, a `Pair` from `to`, or a list from
 * `listOf`. A racer that stores one in a field or an array can hang the run until Lincheck's
 * timeout. A thread that reads such a list after another thread created it can fail the run with an
 * internal error. Objects that the scenario creates with a constructor call are fine.
 *
 * [RaceScope] does both. It keeps the racers in a list and their outcomes as `Result`s, so a
 * scenario here can't use it. Start the racers with [raceReads] or [raceSuspendingReads], which
 * keep everything in arrays.
 */
fun lincheckRelaxedMemoryTest(invocations: Int = lincheckInvocations, scenario: () -> Unit) {
  Lincheck.runConcurrentTest(invocations, LincheckSettings.MemoryModel.RelaxedJava) { scenario() }
}

/**
 * Runs [scenario] like [lincheckRelaxedMemoryTest] and expects Lincheck to report a schedule that
 * breaks it in the expected way. [expectedFailure] is text from Lincheck's report.
 */
fun expectRelaxedMemoryFailure(
  expectedFailure: String,
  invocations: Int = lincheckInvocations,
  scenario: () -> Unit,
) {
  expectReportedFailure(expectedFailure, invocations) {
    lincheckRelaxedMemoryTest(invocations, scenario)
  }
}

/**
 * Runs each reader on its own thread and returns what they returned, in order.
 *
 * This is the racer for [lincheckRelaxedMemoryTest]. Readers return an `Int` so the results fit in
 * a plain array. A reader that throws ends its thread and leaves 0 in its slot, so have readers
 * return something else when they succeed.
 */
fun raceReads(vararg readers: () -> Int): IntArray {
  val seen = IntArray(readers.size)
  val threads = arrayOfNulls<Thread>(readers.size)
  for (index in readers.indices) {
    val reader = readers[index]
    threads[index] = thread { seen[index] = reader() }
  }
  for (thread in threads) {
    thread!!.join()
  }

  return seen
}

/**
 * Runs each suspending reader on its own thread, like [raceReads].
 *
 * A reader that suspends is finished by the thread that resumes it, and its thread moves on. A
 * reader that's still suspended once every thread is done leaves 0 in its slot.
 */
fun raceSuspendingReads(vararg readers: suspend () -> Int): IntArray {
  val seen = IntArray(readers.size)
  val threads = arrayOfNulls<Thread>(readers.size)
  for (index in readers.indices) {
    val reader = readers[index]
    threads[index] = thread {
      // This returns the reader's value unless the reader suspends.
      val returned = reader.startCoroutineUninterceptedOrReturn(ReadContinuation(seen, index))
      if (returned !== COROUTINE_SUSPENDED) {
        seen[index] = returned as Int
      }
    }
  }
  for (thread in threads) {
    thread!!.join()
  }

  return seen
}

/**
 * Stores what a suspended reader returns once another thread resumes it.
 *
 * It keeps the value and drops the `Result` around it. A `Result` kept in a field is boxed, and
 * Lincheck 4.0 can hang on that box under the relaxed model.
 */
private class ReadContinuation(private val seen: IntArray, private val index: Int) :
  Continuation<Int> {
  override val context: CoroutineContext
    get() = EmptyCoroutineContext

  override fun resumeWith(result: Result<Int>) {
    seen[index] = result.getOrThrow()
  }
}
