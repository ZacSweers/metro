// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.internal

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class IndexedBindingCacheTest {
  @Test
  fun `a provider slot retries after failure and caches null`() {
    var attempts = 0
    val dispatcher = SwitchingProvider {
      if (++attempts == 1) {
        throw UnsupportedOperationException()
      }

      null
    }
    val cache = IndexedBindingCache(dispatcher, size = 1)
    val provider = cache.provider<String?>(0)

    assertFailsWith<UnsupportedOperationException> { provider() }
    assertSame(provider, cache.provider<String?>(0))
    assertNull(cache.provider<String?>(0)())
    assertNull(provider())
    assertEquals(2, attempts)
  }

  @Test
  fun `provider and lazy share a slot before and after initialization`() {
    val calls = mutableListOf<Int>()
    lateinit var cache: IndexedBindingCache
    val dispatcher = SwitchingProvider { id ->
      calls += id
      when (id) {
        0 -> Any()
        1 -> listOf(cache.get<Any>(0))
        else -> error("Unexpected ID $id")
      }
    }
    cache = IndexedBindingCache(dispatcher, size = 2)
    val provider = cache.provider<List<Any>>(1)
    val lazy = DoubleCheck.lazy(cache.provider<List<Any>>(1))

    assertSame<Any>(provider, lazy)
    assertFalse(lazy.isInitialized())
    assertTrue(calls.isEmpty())

    val value = provider()
    assertTrue(lazy.isInitialized())
    assertSame(value, lazy.value)
    assertSame(provider, cache.provider<List<Any>>(1))
    assertSame(value.single(), cache.get(0))
    assertEquals(listOf(1, 0), calls)
  }

  @Test
  fun `each ID caches its own value including null`() {
    val calls = mutableListOf<Int>()
    lateinit var cache: IndexedBindingCache
    val dispatcher = SwitchingProvider { id ->
      calls += id
      when (id) {
        0 -> listOf(cache.get<String?>(2))
        2 -> null
        else -> error("Unexpected ID $id")
      }
    }
    cache = IndexedBindingCache(dispatcher, size = 3)

    assertTrue(calls.isEmpty())
    val first = cache.get<List<String?>>(0)
    assertEquals(listOf(null), first)
    assertSame(first, cache.get(0))
    assertNull(cache.get<String?>(2))
    assertEquals(listOf(0, 2), calls)
  }

  @Test
  fun `a cached switching provider is returned without invoking it`() {
    val provider = DoubleCheck.switchingProvider<Any>({ error("Invoked") }, 0)
    val cache = IndexedBindingCache({ provider }, size = 1)

    assertSame(provider, cache.get(0))
    assertSame(provider, cache.get(0))
  }

  @Test
  fun `a failed initialization retries the same ID`() {
    val calls = mutableListOf<Int>()
    val dispatcher = SwitchingProvider { id ->
      calls += id
      if (calls.size == 1) {
        throw UnsupportedOperationException()
      }

      Any()
    }
    val cache = IndexedBindingCache(dispatcher, size = 2)

    assertFailsWith<UnsupportedOperationException> { cache.get<Any>(1) }
    assertSame(cache.get<Any>(1), cache.get(1))
    assertEquals(listOf(1, 1), calls)
  }

  @Test
  fun `reentrant initialization accepts the same instance`() {
    val instance = Any()
    val cache = reentrantCache(instance)

    assertSame(instance, cache.get(0))
    assertSame(instance, cache.get(0))
  }

  @Test
  fun `reentrant initialization accepts null from both calls`() {
    val cache = reentrantCache(null)

    assertNull(cache.get<String?>(0))
    assertNull(cache.get<String?>(0))
  }

  @Test
  fun `reentrant initialization rejects a different result after publishing null`() {
    val cache = reentrantCache(inner = null, outer = Any())

    assertFailsWith<IllegalStateException> { cache.get<Any?>(0) }
    assertNull(cache.get<Any?>(0))
  }

  @Test
  fun `reentrant initialization rejects distinct instances and keeps the first result`() {
    val instance = mutableListOf(1)
    val cache = reentrantCache(instance, mutableListOf(1))

    assertFailsWith<IllegalStateException> { cache.get<MutableList<Int>>(0) }
    assertSame(instance, cache.get(0))
  }

  @Test
  fun `a recursive null result survives a failure in the outer call`() {
    val calls = SimpleCounter()
    lateinit var cache: IndexedBindingCache
    val dispatcher = SwitchingProvider { id ->
      if (calls.getAndIncrement() == 0) {
        assertNull(cache.get<String?>(id))
        throw UnsupportedOperationException()
      }

      null
    }
    cache = IndexedBindingCache(dispatcher, size = 1)

    assertFailsWith<UnsupportedOperationException> { cache.get<String?>(0) }
    assertNull(cache.get<String?>(0))
    assertEquals(2, calls.count)
  }

  private fun reentrantCache(inner: Any?, outer: Any? = inner): IndexedBindingCache {
    val calls = SimpleCounter()
    lateinit var cache: IndexedBindingCache
    val dispatcher = SwitchingProvider { id ->
      if (calls.getAndIncrement() == 0) {
        cache.get<Any?>(id)
        outer
      } else {
        inner
      }
    }
    cache = IndexedBindingCache(dispatcher, size = 1)
    return cache
  }
}
