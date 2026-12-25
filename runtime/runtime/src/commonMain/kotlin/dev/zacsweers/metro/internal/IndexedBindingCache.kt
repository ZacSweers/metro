// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.internal

import dev.zacsweers.metro.Provider
import kotlin.concurrent.atomics.ExperimentalAtomicApi

/**
 * Caches scoped values and their providers in one atomic array per graph or shard. Each binding's
 * ID in the shared [SwitchingProvider] doubles as its array index. An unused binding takes up one
 * empty slot.
 *
 * The compiler assigns each slot to either [get] or [provider]. A provider slot keeps the same
 * provider for the life of the graph. Direct requests for that binding call the provider. The
 * provider releases its dispatcher after it caches the value.
 *
 * The first read of a value slot uses compare-and-set to install a [DoubleCheckInitGuard] in the
 * empty slot (`null`). A thread that enters the guard rechecks the slot in case another thread
 * filled it while it waited.
 *
 * ```text
 * Thread A                       slots[2]      Thread B
 * --------                       --------      --------
 * get<Client>(2)                 null
 * install guard ---------------> guard
 * enter guard, recheck slot                    get<Client>(2)
 * dispatcher(2) creates client                 wait for guard
 * store result ----------------> client
 * leave guard                                  enter guard, recheck slot
 * return client                                return the same client
 *
 * get<Client>(2) <-------------- client
 * ```
 *
 * The value replaces the guard. Later reads need just one atomic load. A separate marker
 * distinguishes a cached `null` from an empty slot. Different slots can initialize concurrently.
 *
 * A recursive call on the same thread can store the value first. The outer call must return that
 * same instance or [reentrantCheck] throws. If initialization fails before a value is stored, the
 * next reader retries with the same guard.
 */
@OptIn(ExperimentalAtomicApi::class)
public class IndexedBindingCache(private val dispatcher: SwitchingProvider, size: Int) {
  private val slots = newIndexedBindingCacheSlots(size)

  /**
   * Returns the cached value for [id], including null. Concurrent readers share one result. The
   * compiler supplies the binding's type [T] for each [id].
   */
  @Suppress("UNCHECKED_CAST")
  public fun <T> get(id: Int): T {
    val slot = slots.loadAt(id) ?: install(id, keepProvider = false)
    if (slot is Initializer) {
      return initialize(id, slot) as T
    }

    return unpack(slot) as T
  }

  /** Returns the provider that won the race to fill this slot. Any caller can initialize it. */
  @Suppress("UNCHECKED_CAST")
  public fun <T> provider(id: Int): Provider<T> =
    (slots.loadAt(id) ?: install(id, keepProvider = true)) as Provider<T>

  // Keep allocation and compare-and-set off the path the JVM inlines for cached reads.
  private fun install(id: Int, keepProvider: Boolean): Any {
    val initializer: Any =
      if (keepProvider) {
        DoubleCheck.switchingProvider<Any?>(dispatcher, id)
      } else {
        Initializer()
      }

    if (slots.compareAndSetAt(id, null, initializer)) {
      return initializer
    }

    // In a value slot the winner may already have replaced its guard with the value.
    return slots.loadAt(id)!!
  }

  private fun initialize(id: Int, guard: Initializer): Any? = guard.guarded {
    val current = slots.loadAt(id)
    if (current !== guard) {
      return@guarded unpack(current)
    }

    val value = dispatcher(id)

    // A recursive request can publish a value while the dispatcher is running.
    val published = slots.loadAt(id)
    if (published === guard) {
      slots.storeAt(id, value ?: CACHED_NULL)
    } else {
      reentrantCheck(unpack(published), value)
    }

    value
  }

  private fun unpack(slot: Any?): Any? =
    if (slot === CACHED_NULL) {
      null
    } else {
      slot
    }

  // The binding itself can return a provider or any other DoubleCheckInitGuard.
  private class Initializer : DoubleCheckInitGuard()
}
