// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
@file:OptIn(ExperimentalMetroCoroutinesApi::class)

package dev.zacsweers.metro.internal

import dev.zacsweers.metro.ExperimentalMetroCoroutinesApi

/**
 * Dispatches to a suspend binding. Its IDs are independent of [SwitchingProvider] IDs.
 *
 * As with [SwitchingProvider], a generated class can also implement
 * [SuspendProvider][dev.zacsweers.metro.SuspendProvider]. Its no-argument `invoke()` uses the
 * instance's ID. Each scoped binding passes its own ID to the shared dispatcher.
 */
public fun interface SuspendSwitchingProvider {
  public suspend operator fun invoke(id: Int): Any?
}

/** Each binding has its own mutex and cycle check even when it shares a dispatcher. */
internal class SuspendDoubleCheckSwitchingProvider<T>(
  dispatcher: SuspendSwitchingProvider,
  private val id: Int,
  /** Only providers installed as temporary guards belong to a cache. */
  internal val cache: SuspendIndexedBindingCache?,
) : MemoizingSuspendProvider<T, SuspendSwitchingProvider>(dispatcher) {
  override fun onInitialized(value: T) {
    cache?.publish(id, value)
  }

  override suspend fun invoke(): T = getOrInitialize { dispatcher ->
    @Suppress("UNCHECKED_CAST")
    dispatcher(id) as T
  }
}
