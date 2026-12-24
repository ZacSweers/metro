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
import kotlin.js.JsStatic
import kotlin.jvm.JvmStatic

/** @see [BaseDoubleCheck] */
public class DoubleCheck<T> private constructor(provider: Provider<T>) :
  BaseDoubleCheck<T>(provider) {

  public companion object {
    /** Returns a [Provider] that caches the value from the given delegate provider. */
    @JvmStatic
    @JsStatic
    public fun <P : Provider<T>, T> provider(delegate: P): Provider<T> {
      if (delegate is DoubleCheck<*> || delegate is DoubleCheckSwitchingProvider<*>) {
        /*
         * This should be a rare case, but if we have a scoped @Binds that delegates to a scoped
         * binding, we shouldn't cache the value again.
         */
        return delegate
      }
      return DoubleCheck(delegate)
    }

    /** Returns a [Lazy] that caches the value from the given provider. */
    @JvmStatic
    @JsStatic
    public fun <P : Provider<T>, T> lazy(provider: P): Lazy<T> {
      if (provider is Lazy<*>) {
        @Suppress("UNCHECKED_CAST") val lazy = provider as Lazy<T>
        // Avoids memoizing a value that is already memoized.
        // NOTE: There is a pathological case where Provider<P> may implement Lazy<L>, but P and L
        // are different types. In Dagger this can happen with a covariant return type on get().
        // In Metro, invoke() and value can have unrelated types. The cast is safe for DoubleCheck<T>
        // and DoubleCheckSwitchingProvider<T> because both inherit Provider<T> and Lazy<T> from
        // MemoizingProvider with the same T.
        return lazy
      }
      return DoubleCheck(provider)
    }

    /** Caches the value of binding [id] from the shared [dispatcher]. */
    @JvmStatic
    @JsStatic
    public fun <T> switchingProvider(dispatcher: SwitchingProvider, id: Int): Provider<T> =
      DoubleCheckSwitchingProvider(dispatcher, id)
  }
}
