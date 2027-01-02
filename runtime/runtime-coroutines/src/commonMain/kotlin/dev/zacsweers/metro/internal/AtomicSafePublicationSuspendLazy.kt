// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
@file:OptIn(ExperimentalMetroCoroutinesApi::class, ExperimentalAtomicApi::class)

package dev.zacsweers.metro.internal

import dev.zacsweers.metro.ExperimentalMetroCoroutinesApi
import dev.zacsweers.metro.SuspendLazy
import dev.zacsweers.metro.SuspendProvider
import kotlin.concurrent.Volatile
import kotlin.concurrent.atomics.AtomicReference
import kotlin.concurrent.atomics.ExperimentalAtomicApi

private val UNINITIALIZED = Any()

/**
 * A [SuspendLazy] implementation using safe publication via compare-and-set.
 *
 * Multiple threads may compute the value redundantly, but only the first to CAS wins. Modeled after
 * Kotlin stdlib's `SafePublicationLazyImpl`.
 *
 * Native uses this for `LazyThreadSafetyMode.PUBLICATION`. It's written against the common atomics
 * so the JVM tests can model-check it too. JVM has its own `SafePublicationSuspendLazy`, which
 * saves the [AtomicReference] allocation with a field updater.
 */
internal class AtomicSafePublicationSuspendLazy<T>(initializer: suspend () -> T) :
  SuspendLazy<T>, SuspendProvider<T> {
  @Volatile private var initializer: (suspend () -> T)? = initializer
  private val atomicValue = AtomicReference<Any?>(UNINITIALIZED)

  override suspend fun invoke(): T = await()

  @Suppress("UNCHECKED_CAST")
  override suspend fun await(): T {
    val result = atomicValue.load()
    if (result !== UNINITIALIZED) {
      return result as T
    }

    val initializerRef = initializer
    // if the initializer is already null, another thread won the race
    if (initializerRef != null) {
      val newValue = initializerRef()
      if (atomicValue.compareAndSet(UNINITIALIZED, newValue)) {
        initializer = null
        return newValue
      }
    }

    return atomicValue.load() as T
  }

  override fun isInitialized(): Boolean = atomicValue.load() !== UNINITIALIZED

  override fun toString(): String =
    if (isInitialized()) {
      "SuspendLazy(value=${atomicValue.load()})"
    } else {
      "SuspendLazy(value=<not initialized>)"
    }
}
