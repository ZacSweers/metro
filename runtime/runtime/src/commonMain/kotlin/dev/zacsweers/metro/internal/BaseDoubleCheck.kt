/*
 * Copyright (C) 2016 The Dagger Authors.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package dev.zacsweers.metro.internal

import dev.zacsweers.metro.Provider
import kotlin.concurrent.Volatile

internal val UNINITIALIZED = Any()

// An empty switching cache slot holds null, so a cached null needs its own marker.
internal val CACHED_NULL = Any()

/**
 * A [Lazy] and [Provider] implementation that memoizes the value returned from a delegate
 * [Provider]. The provider instance is released after it returns successfully.
 *
 * [DoubleCheck] and the Dagger and Guice adapters use this specialization of [MemoizingProvider].
 */
public abstract class BaseDoubleCheck<T>(provider: Provider<T>) :
  MemoizingProvider<T, Provider<T>>(provider) {
  private var delegate: Provider<T>? = provider

  override val value: T
    get() = getOrInitialize(initialize = { delegate!!.invoke() }, release = { delegate = null })
}

/**
 * [Provider] and [Lazy] requests for the same binding share one cached value. Each subclass
 * keeps its [D] delegate typed so R8 can inline the call. A shared [SwitchingProvider] needs no
 * [Provider] adapter per ID. Each binding releases its delegate after successful initialization.
 *
 * The constructor keeps its original signature for binary compatibility.
 *
 * Platform-specific synchronization is provided by the [DoubleCheckInitGuard] superclass (the
 * instance's own monitor on JVM, a parking init guard on native, no-op on JS/Wasm).
 *
 * Ported from Dagger's `DoubleCheck` with modifications for KMP support.
 */
public sealed class MemoizingProvider<T, D : Any>(@Suppress("UNUSED_PARAMETER") delegate: D) :
  DoubleCheckInitGuard(), Provider<T>, Lazy<T> {
  @Volatile private var _value: Any? = UNINITIALIZED

  // Inline the delegate call so a switching provider doesn't need a lambda to capture its ID.
  internal inline fun getOrInitialize(initialize: () -> T, release: () -> Unit): T {
    val result1 = _value
    if (result1 !== UNINITIALIZED) {
      @Suppress("UNCHECKED_CAST")
      return result1 as T
    }

    return guarded {
      val result2 = _value
      if (result2 !== UNINITIALIZED) {
        @Suppress("UNCHECKED_CAST") (result2 as T)
      } else {
        val typedValue = initialize()
        val current = _value
        if (current !== UNINITIALIZED) {
          reentrantCheck(current, typedValue)
        }

        _value = typedValue
        // Release the delegate for collection only after successful publication.
        release()
        typedValue
      }
    }
  }

  override fun isInitialized(): Boolean = _value !== UNINITIALIZED

  override fun invoke(): T = value

  override fun toString(): String =
    if (isInitialized()) {
      "DoubleCheck(value=$_value)"
    } else {
      "DoubleCheck(value=<not initialized>)"
    }
}

/**
 * Checks to see if creating the new instance has resulted in a recursive call. If it has, and the
 * new instance is the same as the current instance, return the instance. However, if the new
 * instance differs from the current instance, an [IllegalStateException] is thrown.
 *
 * Instances are compared by identity, like Dagger. Two equal but distinct instances would mean the
 * scoped provider handed out more than one object. Boxed primitives and value classes can also fail
 * this check if each call boxes them separately.
 */
@PublishedApi
internal fun reentrantCheck(currentInstance: Any?, newInstance: Any?): Any? {
  val isReentrant = currentInstance !== UNINITIALIZED
  check(!isReentrant || currentInstance === newInstance) {
    "Scoped provider was invoked recursively returning different results: $currentInstance & $newInstance. This is likely due to a circular dependency."
  }
  return newInstance
}
