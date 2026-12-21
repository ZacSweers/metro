/*
 * Copyright 2020 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package dev.zacsweers.metro.compiler

import java.util.concurrent.ForkJoinPool
import java.util.concurrent.ForkJoinTask

internal fun <T, R : Any> Iterable<T>.mapNotNullToSet(transform: (T) -> R?): Set<R> {
  return mapNotNullTo(mutableSetOf(), transform)
}

internal fun <T, R : Any> Sequence<T>.mapNotNullToSet(transform: (T) -> R?): Set<R> {
  return mapNotNullTo(mutableSetOf(), transform)
}

internal inline fun <T, reified R> List<T>.mapToArray(transform: (T) -> R): Array<R> {
  return Array(size) { transform(get(it)) }
}

internal inline fun <T, reified R> Array<T>.mapToArray(transform: (T) -> R): Array<R> {
  return Array(size) { transform(get(it)) }
}

internal inline fun <T, C : Collection<T>, O> C.ifNotEmpty(body: C.() -> O?): O? =
  if (isNotEmpty()) this.body() else null

internal fun <T, R> Iterable<T>.mapToSetWithDupes(transform: (T) -> R): Pair<Set<R>, Set<R>> {
  val dupes = mutableSetOf<R>()
  val destination = mutableSetOf<R>()
  for (item in this) {
    val transformed = transform(item)
    if (!destination.add(transformed)) {
      dupes += transformed
    }
  }
  return destination to dupes
}

/**
 * Maps items in parallel using the supplied [ForkJoinPool]. A nested call in the same pool can
 * use [ForkJoinTask.join] to help with queued work and avoid thread starvation. A caller in another
 * pool must submit tasks to the supplied pool so its parallelism limit applies.
 *
 * Results are returned in the same order as the input.
 * Failed calls join every task before rethrowing the first failure in input order.
 */
internal fun <T, R> List<T>.parallelMap(
  forkJoinPool: ForkJoinPool,
  transform: (T) -> R,
): List<R> {
  if (size <= 1) {
    return map(transform)
  }

  // fork() queues work on the caller's pool.
  val onPoolThread = ForkJoinTask.getPool() === forkJoinPool
  val tasks =
    map { item ->
      val task = ForkJoinTask.adapt<R> { transform(item) }
      if (onPoolThread) {
        task.fork()
      } else {
        forkJoinPool.submit(task)
      }
    }

  // Join all tasks. Work-stealing keeps the thread active while waiting.
  val results = ArrayList<R>(size)
  var firstFailure: Throwable? = null
  for (task in tasks) {
    try {
      results += task.join()
    } catch (failure: Throwable) {
      val previousFailure = firstFailure
      if (previousFailure == null) {
        firstFailure = failure
      } else if (failure !== previousFailure) {
        previousFailure.addSuppressed(failure)
      }
    }
  }
  firstFailure?.let { throw it }
  return results
}
