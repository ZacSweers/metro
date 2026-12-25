// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
@file:OptIn(ExperimentalMetroCoroutinesApi::class)

package dev.zacsweers.metro.internal

import dev.zacsweers.metro.ExperimentalMetroCoroutinesApi
import dev.zacsweers.metro.SuspendProvider
import kotlin.concurrent.atomics.ExperimentalAtomicApi

/**
 * Caches scoped suspend values and their providers in one atomic array per graph or shard. Each
 * binding's ID in the shared [SuspendSwitchingProvider] doubles as its array index. An unused
 * binding takes up one empty slot.
 *
 * The compiler assigns each slot to either [get] or [provider]. A provider slot keeps the same
 * provider for the life of the graph. Direct requests for that binding call the provider. The
 * provider releases its dispatcher after it caches the value.
 *
 * The first read of a value slot uses compare-and-set to install a temporary provider in the empty
 * slot (`null`). The provider holds its mutex even when the dispatcher suspends. Other coroutines
 * requesting the same binding suspend on that mutex. Different slots can initialize concurrently.
 *
 * ```text
 * Coroutine A                    slots[2]      Coroutine B
 * -----------                    --------      -----------
 * get<Token>(2)                  null
 * install provider ------------> provider
 * lock provider's mutex
 * dispatcher(2) suspends                       get<Token>(2)
 *                                              suspend on provider's mutex
 * resume with token
 * store result ----------------> token
 * unlock mutex                                 acquire mutex, read provider's result
 * return token                                 return the same token
 *
 * get<Token>(2) <--------------- token
 * ```
 *
 * The provider saves the result for callers already waiting on it. It then writes the result to the
 * slot so later reads skip the provider and its mutex. A separate marker distinguishes a cached
 * `null` from an empty slot.
 *
 * If initialization fails or is cancelled, the provider stays in the slot. A waiter or the next
 * caller can retry. [MemoizingSuspendProvider] detects recursive requests from the initializer or
 * its child coroutines so they don't wait on their own mutex.
 */
@OptIn(ExperimentalAtomicApi::class)
public class SuspendIndexedBindingCache(
  private val dispatcher: SuspendSwitchingProvider,
  size: Int,
) {
  private val slots = newIndexedBindingCacheSlots(size)

  /**
   * Returns the cached value for [id], including null. Concurrent callers share one result. The
   * compiler supplies the binding's type [T] for each [id].
   */
  @Suppress("UNCHECKED_CAST")
  public suspend fun <T> get(id: Int): T {
    val slot = slots.loadAt(id) ?: install(id, keepProvider = false)

    // A binding can return a switching provider. Only invoke one installed by this cache.
    if (slot is SuspendDoubleCheckSwitchingProvider<*> && slot.cache === this) {
      return (slot as SuspendDoubleCheckSwitchingProvider<T>)()
    }

    val value =
      if (slot === CACHED_SUSPEND_NULL) {
        null
      } else {
        slot
      }
    return value as T
  }

  /** Returns the provider that won the race to fill this slot. Any caller can initialize it. */
  @Suppress("UNCHECKED_CAST")
  public fun <T> provider(id: Int): SuspendProvider<T> =
    (slots.loadAt(id) ?: install(id, keepProvider = true)) as SuspendProvider<T>

  // Keep allocation and compare-and-set off the path the JVM inlines for cached reads.
  private fun install(id: Int, keepProvider: Boolean): Any {
    // Only a temporary provider replaces itself with its result.
    val cache =
      if (keepProvider) {
        null
      } else {
        this
      }
    val initializer = SuspendDoubleCheckSwitchingProvider<Any?>(dispatcher, id, cache)

    if (slots.compareAndSetAt(id, null, initializer)) {
      return initializer
    }

    // In a value slot the winner may already have replaced its initializer with the value.
    return slots.loadAt(id)!!
  }

  internal fun publish(id: Int, value: Any?) {
    slots.storeAt(id, value ?: CACHED_SUSPEND_NULL)
  }
}
