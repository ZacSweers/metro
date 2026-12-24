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
@file:OptIn(ExperimentalMetroCoroutinesApi::class)

package dev.zacsweers.metro.internal

import dev.zacsweers.metro.ExperimentalMetroCoroutinesApi
import dev.zacsweers.metro.SuspendProvider
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield

class SuspendSwitchingProviderTest {
  @Test
  fun `one binding can initialize another on the same dispatcher`() = runTest {
    val calls = mutableListOf<Int>()
    lateinit var dependency: SuspendProvider<Any>
    val dispatcher = SuspendSwitchingProvider { id ->
      calls += id
      when (id) {
        0 -> listOf(dependency())
        1 -> Any()
        else -> error("Unexpected ID $id")
      }
    }
    val parent = SuspendDoubleCheck.switchingProvider<List<Any>>(dispatcher, 0)
    dependency = SuspendDoubleCheck.switchingProvider(dispatcher, 1)

    val result = parent()
    assertSame(result, parent())
    assertSame(result.single(), dependency())
    assertEquals(listOf(0, 1), calls)
  }

  @Test
  fun `provider and lazy reuse the same nullable cache`() = runTest {
    var calls = 0
    val dispatcher = SuspendSwitchingProvider {
      calls++
      null
    }
    val provider = SuspendDoubleCheck.switchingProvider<String?>(dispatcher, 0)
    val lazy = SuspendDoubleCheck.lazy(provider)

    assertSame(provider, SuspendDoubleCheck.provider(provider))
    assertSame<Any>(provider, lazy)
    assertFalse(lazy.isInitialized())
    assertNull(lazy.await())
    assertTrue(lazy.isInitialized())
    assertNull(provider())
    assertEquals(1, calls)
  }

  @Test
  fun `ordinary and indexed calls resume with their own IDs`() = runTest {
    val calls = mutableListOf<Int>()
    val dispatcher = object : SuspendSwitchingProvider, SuspendProvider<Int> {
      override suspend fun invoke(): Int = invoke(3)

      override suspend fun invoke(id: Int): Int {
        calls += id
        yield()
        return id
      }
    }
    val ordinary = SuspendDoubleCheck.provider(dispatcher)
    val indexed = SuspendDoubleCheck.switchingProvider<Int>(dispatcher, 7)

    assertEquals(3, ordinary())
    assertEquals(7, indexed())
    assertEquals(3, ordinary())
    assertEquals(7, indexed())
    assertEquals(listOf(3, 7), calls)
  }

  @Test
  fun `a failed initialization retries the same ID`() = runTest {
    val attempts = mutableListOf<Int>()
    val dispatcher = SuspendSwitchingProvider { id ->
      attempts += id
      if (attempts.size == 1) {
        throw IllegalArgumentException("First attempt failed")
      }

      id
    }
    val provider = SuspendDoubleCheck.switchingProvider<Int>(dispatcher, 7)

    assertFailsWith<IllegalArgumentException> { provider() }
    assertEquals(7, provider())
    assertEquals(7, provider())
    assertEquals(listOf(7, 7), attempts)
  }

  @Test
  fun `a cycle through another ID fails before waiting on the first cache`() = runTest {
    lateinit var first: SuspendProvider<Any>
    lateinit var second: SuspendProvider<Any>
    val dispatcher = SuspendSwitchingProvider { id ->
      if (id == 0) {
        second()
      } else {
        first()
      }
    }
    first = SuspendDoubleCheck.switchingProvider(dispatcher, 0)
    second = SuspendDoubleCheck.switchingProvider(dispatcher, 1)

    assertFailsWith<IllegalStateException> { first() }
  }

  @Test
  fun `a waiter retries after the initializer is cancelled`() = runTest {
    val entered = CompletableDeferred<Unit>()
    val dispatcher = SuspendSwitchingProvider {
      if (entered.complete(Unit)) {
        awaitCancellation()
      }

      Any()
    }
    val provider = SuspendDoubleCheck.switchingProvider<Any>(dispatcher, 0)
    val initializer = launch { provider() }
    entered.await()

    val waiter = async { provider() }
    yield()
    assertFalse(waiter.isCompleted)
    initializer.cancelAndJoin()

    assertSame(waiter.await(), provider())
  }
}
