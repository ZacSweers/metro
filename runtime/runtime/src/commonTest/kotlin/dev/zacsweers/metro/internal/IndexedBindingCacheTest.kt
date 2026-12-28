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
  fun `provider and lazy share a slot before and after initialization`() {
    val calls = mutableListOf<Int>()
    val cache =
      newCache(size = 2) { id ->
        calls += id
        when (id) {
          0 -> null
          1 -> listOf(get<String?>(0))
          else -> error("Unexpected ID $id")
        }
      }
    val provider = cache.provider<List<String?>>(1)
    val lazy = DoubleCheck.lazy(cache.provider<List<String?>>(1))

    assertSame<Any>(provider, lazy)
    assertFalse(lazy.isInitialized())
    assertTrue(calls.isEmpty())

    val value = provider()
    assertTrue(lazy.isInitialized())
    assertSame(value, lazy.value)
    assertSame(provider, cache.provider<List<String?>>(1))
    assertNull(value.single())
    assertNull(cache.get<String?>(0))
    assertEquals(listOf(1, 0), calls)
  }

  @Test
  fun `a cached switching provider is returned without invoking it`() {
    val provider = DoubleCheck.switchingProvider<Any>({ error("Invoked") }, 0)
    val cache = newCache { provider }

    assertSame(provider, cache.get(0))
    assertSame(provider, cache.get(0))
  }

  @Test
  fun `reentrant initialization accepts null from both calls`() {
    val cache = reentrantCache(null)

    assertNull(cache.get<String?>(0))
    assertNull(cache.get<String?>(0))
  }

  @Test
  fun `reentrant initialization rejects distinct instances and keeps the first result`() {
    val instance = mutableListOf(1)
    val cache = reentrantCache(instance) { mutableListOf(1) }

    assertFailsWith<IllegalStateException> { cache.get<MutableList<Int>>(0) }
    assertSame(instance, cache.get(0))
  }

  @Test
  fun `a recursive null result survives a failure in the outer call`() {
    val cache = reentrantCache(null) { throw UnsupportedOperationException() }

    assertFailsWith<UnsupportedOperationException> { cache.get<String?>(0) }
    assertNull(cache.get<String?>(0))
  }

  /** The recursive read publishes the inner result before the outer call finishes. */
  private fun reentrantCache(inner: Any?, outer: () -> Any? = { inner }): IndexedBindingCache {
    val calls = SimpleCounter()

    return newCache { id ->
      when (calls.getAndIncrement()) {
        0 -> {
          assertSame(inner, get<Any?>(id))
          outer()
        }

        1 -> inner
        else -> error("Already initialized")
      }
    }
  }

  /** A binding can resolve other slots in its own cache. */
  private fun newCache(
    size: Int = 1,
    create: IndexedBindingCache.(Int) -> Any?,
  ): IndexedBindingCache {
    lateinit var cache: IndexedBindingCache
    cache = IndexedBindingCache({ id -> cache.create(id) }, size)
    return cache
  }
}
