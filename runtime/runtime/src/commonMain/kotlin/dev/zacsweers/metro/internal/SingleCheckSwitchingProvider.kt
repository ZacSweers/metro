/*
 * Copyright (C) 2026 The Dagger Authors.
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
import kotlin.js.JsStatic
import kotlin.jvm.JvmStatic

/**
 * Caches the result of a [SwitchingProvider] for one ID without locking. Concurrent first reads
 * can return different instances. Later calls reuse the last one published. This rules out
 * implementing [Lazy], which must keep the first value it returns.
 *
 * Ported from Dagger's `SingleCheckSwitchingProvider` for Kotlin Multiplatform.
 */
public class SingleCheckSwitchingProvider<T> private constructor(
  provider: SwitchingProvider,
  private val id: Int,
) : Provider<T> {
  @Volatile private var provider: SwitchingProvider? = provider
  @Volatile private var instance: Any? = UNINITIALIZED

  override fun invoke(): T {
    var local = instance
    if (local === UNINITIALIZED) {
      // Read the volatile provider once because another caller can clear it.
      val providerReference = provider
      if (providerReference == null) {
        // The other caller published the instance before clearing the provider.
        local = instance
      } else {
        local = providerReference(id)
        instance = local

        // Drop the reference to the graph through the dispatcher.
        provider = null
      }
    }

    @Suppress("UNCHECKED_CAST")
    return local as T
  }

  public companion object {
    /** Returns a [Provider] that caches the value for [id] from [provider]. */
    @JvmStatic
    @JsStatic
    public fun <T> provider(provider: SwitchingProvider, id: Int): Provider<T> =
      SingleCheckSwitchingProvider(provider, id)
  }
}
