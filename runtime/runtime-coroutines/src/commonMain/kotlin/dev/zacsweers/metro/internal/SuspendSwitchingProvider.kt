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
) : MemoizingSuspendProvider<T, SuspendSwitchingProvider>(dispatcher) {
  override suspend fun invoke(): T = getOrInitialize { dispatcher ->
    @Suppress("UNCHECKED_CAST")
    dispatcher(id) as T
  }
}
