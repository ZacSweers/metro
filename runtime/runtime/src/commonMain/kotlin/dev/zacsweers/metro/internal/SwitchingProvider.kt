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

/**
 * Dispatches to a binding in a generated graph or shard. A single dispatcher can return values of
 * different types. The generated code pairs each ID with its result type.
 *
 * A generated class can also implement [Provider][dev.zacsweers.metro.Provider]. Its no-argument
 * `invoke()` uses the ID stored on that instance. Scoped bindings and assisted factories can share
 * one dispatcher because each passes its own ID to `invoke(id)`.
 *
 * Dagger keeps these interfaces separate for JVMs running with `-Xverify:none`. Declaring both
 * interfaces directly on the generated class ensures a child class loader loads `Provider` when
 * it loads that class.
 */
public fun interface SwitchingProvider {
  public operator fun invoke(id: Int): Any?
}

/**
 * Each instance caches one scoped binding and releases the dispatcher after initialization succeeds.
 * Two wrappers for the same dispatcher and ID would have separate caches. [DoubleCheck.lazy] reuses
 * the provider so both requests see the same value.
 */
internal class DoubleCheckSwitchingProvider<T>(dispatcher: SwitchingProvider, private val id: Int) :
  MemoizingProvider<T, SwitchingProvider>(dispatcher) {
  private var delegate: SwitchingProvider? = dispatcher

  override val value: T
    get() =
      getOrInitialize(
        initialize = {
          @Suppress("UNCHECKED_CAST")
          delegate!!.invoke(id) as T
        },
        release = { delegate = null },
      )
}
