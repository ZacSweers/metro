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
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class SwitchingProviderTest {
  @Test
  fun `bindings on one dispatcher initialize independently and cache null`() {
    val calls = mutableListOf<Int>()
    lateinit var dependency: Provider<String?>
    val dispatcher = SwitchingProvider { id ->
      calls += id
      when (id) {
        0 -> null
        1 -> listOf(dependency())
        else -> error("Unexpected ID $id")
      }
    }
    dependency = DoubleCheck.switchingProvider(dispatcher, 0)
    val consumer = DoubleCheck.switchingProvider<List<String?>>(dispatcher, 1)

    assertTrue(calls.isEmpty())
    val first = consumer()
    assertNull(first.single())
    assertSame(first, consumer())
    assertNull(dependency())
    assertEquals(listOf(1, 0), calls)
  }

  @Test
  fun `provider and lazy reuse the switching cache`() {
    val provider = DoubleCheck.switchingProvider<Any>(SwitchingProvider { Any() }, 0)
    val lazy = DoubleCheck.lazy(provider)

    assertSame(provider, DoubleCheck.provider(provider))
    assertSame<Any>(provider, lazy)
    assertFalse(lazy.isInitialized())
    assertSame(provider(), lazy.value)
    assertTrue(lazy.isInitialized())
  }

  @Test
  fun `ordinary provider calls use the default ID`() {
    val calls = SimpleCounter()
    val dispatcher = object : SwitchingProvider, Provider<Int> {
      override fun invoke(id: Int): Int = id + calls.getAndIncrement()

      override fun invoke(): Int = invoke(3)
    }
    val provider = DoubleCheck.provider(dispatcher)

    assertEquals(3, provider())
    assertEquals(3, provider())
    assertEquals(1, calls.count)
  }

  @Test
  fun `a failed initialization retries the same ID`() {
    checkRetry { dispatcher, id -> DoubleCheck.switchingProvider(dispatcher, id) }
  }

  @Test
  fun `single check retries a failed factory and caches the first success`() {
    checkRetry { dispatcher, id -> SingleCheckSwitchingProvider.provider(dispatcher, id) }
  }

  @Test
  fun `single check caches null`() {
    val calls = SimpleCounter()
    val dispatcher = SwitchingProvider {
      calls.getAndIncrement()
      null
    }
    val provider = SingleCheckSwitchingProvider.provider<Any?>(dispatcher, 0)

    assertNull(provider())
    assertNull(provider())
    assertEquals(1, calls.count)
  }

  private fun checkRetry(createProvider: (SwitchingProvider, Int) -> Provider<Any>) {
    val calls = mutableListOf<Int>()
    val dispatcher = SwitchingProvider { id ->
      calls += id
      if (calls.size == 1) {
        throw UnsupportedOperationException()
      }

      Any()
    }
    val provider = createProvider(dispatcher, 7)

    assertTrue(calls.isEmpty())
    assertFailsWith<UnsupportedOperationException> { provider() }
    assertSame(provider(), provider())
    assertEquals(listOf(7, 7), calls)
  }

  @Test
  fun `reentrant initialization accepts the same instance`() {
    val instance = Any()
    val provider = reentrantProvider { instance }
    assertSame(instance, provider())
  }

  @Test
  fun `reentrant initialization rejects equal but distinct instances`() {
    val provider = reentrantProvider { mutableListOf(1) }
    assertFailsWith<IllegalStateException> { provider() }
  }

  private fun reentrantProvider(create: () -> Any): Provider<Any> {
    val calls = SimpleCounter()
    lateinit var provider: Provider<Any>
    val dispatcher = SwitchingProvider {
      if (calls.getAndIncrement() == 0) {
        provider()
      }

      create()
    }
    provider = DoubleCheck.switchingProvider(dispatcher, 0)

    return provider
  }
}
