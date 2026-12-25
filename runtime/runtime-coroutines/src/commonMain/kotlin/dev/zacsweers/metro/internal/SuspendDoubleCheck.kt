// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
@file:OptIn(ExperimentalMetroCoroutinesApi::class)

package dev.zacsweers.metro.internal

import dev.zacsweers.metro.ExperimentalMetroCoroutinesApi
import dev.zacsweers.metro.SuspendLazy
import dev.zacsweers.metro.SuspendProvider
import kotlin.concurrent.Volatile
import kotlin.coroutines.AbstractCoroutineContextElement
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

private val UNINITIALIZED_SUSPEND = Any()
// A suspend cache slot uses null until the first caller installs a provider.
internal val CACHED_SUSPEND_NULL = Any()

/**
 * A [SuspendProvider] implementation that memoizes the value returned from a delegate
 * [SuspendProvider]. The delegate is released after successful initialization.
 *
 * See [MemoizingSuspendProvider] for the initialization rules.
 */
public class SuspendDoubleCheck<T> private constructor(provider: SuspendProvider<T>) :
  MemoizingSuspendProvider<T, SuspendProvider<T>>(provider) {
  // Keep the delegate typed as SuspendProvider<T> so invocation dispatches through the interface.
  // On Kotlin/JS a fun interface instance isn't a callable JS function. Invoking it through
  // the suspend function type `suspend () -> T` fails at runtime.
  override suspend fun invoke(): T = getOrInitialize { it.invoke() }

  public companion object {
    /** Returns a [SuspendProvider] that caches the value from the given delegate provider. */
    public fun <T> provider(delegate: SuspendProvider<T>): SuspendProvider<T> {
      if (delegate is MemoizingSuspendProvider<*, *>) {
        // Avoid double-wrapping a memoizing provider, as in DoubleCheck.provider.
        // A scoped @Binds can delegate to an already scoped binding.
        return delegate
      }

      return SuspendDoubleCheck(delegate)
    }

    /** Caches the value of suspend binding [id] from the shared [dispatcher]. */
    public fun <T> switchingProvider(
      dispatcher: SuspendSwitchingProvider,
      id: Int,
    ): SuspendProvider<T> = SuspendDoubleCheckSwitchingProvider(dispatcher, id, cache = null)

    /** Returns a [SuspendLazy] that caches the value from the given delegate provider. */
    public fun <T> lazy(delegate: SuspendProvider<T>): SuspendLazy<T> {
      if (delegate is SuspendLazy<*>) {
        // Avoids memoizing a value that is already memoized, same pattern as DoubleCheck.lazy.
        // The cast assumes invoke() and await() return the same type. SuspendDoubleCheck and
        // SuspendDoubleCheckSwitchingProvider inherit SuspendProvider<T> and SuspendLazy<T> from
        // MemoizingSuspendProvider, so both calls share the same T and the same cached value.
        @Suppress("UNCHECKED_CAST")
        return delegate as SuspendLazy<T>
      }

      return SuspendDoubleCheck(delegate)
    }
  }
}

/**
 * Caches one suspend binding and releases its delegate after successful initialization. Modeled
 * after [MemoizingProvider], with synchronization provided by a coroutine [Mutex]. Each binding has
 * its own mutex even when several bindings share a [SuspendSwitchingProvider].
 *
 * Semantics on all platforms:
 * - Single-flight. One caller runs the initializer and concurrent callers suspend and share its
 *   result.
 * - A failed initialization is not cached. The next caller retries.
 * - Cancellation mid-initialization leaves the cache untouched. The next caller recomputes.
 * - A binding that resolves itself during its own initialization fails fast with a circular
 *   dependency error. The delegate runs with a context marker that is inherited by structured child
 *   coroutines. Independent calls outside that initialization chain still wait normally. Separate
 *   initialization chains can still deadlock if each holds one cache and requests the other.
 */
public sealed class MemoizingSuspendProvider<T, D : Any>(delegate: D) :
  SuspendProvider<T>, SuspendLazy<T> {
  private var delegate: D? = delegate
  private val mutex = Mutex()
  @Volatile private var _value: Any? = UNINITIALIZED_SUSPEND

  // Only inline the fast path so both providers share the state machine for initialization.
  internal suspend inline fun getOrInitialize(crossinline initialize: suspend (D) -> T): T {
    val result1 = _value
    if (result1 !== UNINITIALIZED_SUSPEND) {
      @Suppress("UNCHECKED_CAST")
      return result1 as T
    }

    return initializeOnce { initialize(delegate!!) }
  }

  private suspend fun initializeOnce(block: suspend CoroutineScope.() -> T): T {
    val parent = currentCoroutineContext()[SuspendDoubleCheckInitialization]
    check(parent?.contains(mutex) != true) {
      "A suspend value was requested recursively while it was still being initialized. The " +
        "recursive request would wait for that same initialization, likely due to a circular " +
        "dependency."
    }

    return mutex.withLock {
      val result2 = _value
      if (result2 !== UNINITIALIZED_SUSPEND) {
        @Suppress("UNCHECKED_CAST") (result2 as T)
      } else {
        // Keep the marker active until the initializer and its child coroutines finish.
        val initialization = SuspendDoubleCheckInitialization(mutex, parent)
        val typedValue =
          try {
            withContext(initialization, block)
          } finally {
            // Invalidate the marker once this attempt finishes so children that inherited it are
            // not
            // blocked by a stale cycle check on a later retry.
            initialization.deactivate()
          }

        _value = typedValue
        // Null out the reference to the delegate. We are never going to need it again, so we
        // can make it eligible for GC.
        delegate = null
        onInitialized(typedValue)
        typedValue
      }
    }
  }

  /**
   * A temporary switching provider replaces itself in its cache only after initialization succeeds.
   */
  internal open fun onInitialized(value: T) {}

  override suspend fun await(): T = invoke()

  override fun isInitialized(): Boolean = _value !== UNINITIALIZED_SUSPEND

  override fun toString(): String =
    if (isInitialized()) {
      "SuspendDoubleCheck(value=$_value)"
    } else {
      "SuspendDoubleCheck(value=<not initialized>)"
    }
}

/**
 * Tracks active initializers by mutex. Each [MemoizingSuspendProvider] has its own mutex even when
 * several providers share a dispatcher. A [SuspendIndexedBindingCache] slot gets its mutex from the
 * provider installed on first use.
 */
private class SuspendDoubleCheckInitialization(
  // Cleared once the initialization attempt that created this marker completes. A coroutine
  // launched from inside the initializer inherits this element and keeps it forever, so a stale
  // marker from a finished attempt must not be mistaken for an active cycle when that child later
  // makes a legal request for the same binding.
  @Volatile private var owner: Mutex?,
  private val parent: SuspendDoubleCheckInitialization?,
) : AbstractCoroutineContextElement(Key) {
  companion object Key : CoroutineContext.Key<SuspendDoubleCheckInitialization>

  fun deactivate() {
    owner = null
  }

  fun contains(owner: Mutex): Boolean {
    var current: SuspendDoubleCheckInitialization? = this
    while (current != null) {
      if (current.owner === owner) {
        return true
      }
      current = current.parent
    }
    return false
  }
}
