// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
@file:OptIn(ExperimentalMetroCoroutinesApi::class)

package dev.zacsweers.metro.internal

import dev.zacsweers.metro.ExperimentalMetroCoroutinesApi
import kotlin.coroutines.CoroutineContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield

class SuspendIndexedBindingCacheTest {
  @Test
  fun `a second lookup shares a provider while its initializer is suspended`() = runTest {
    val release = CompletableDeferred<Unit>()
    var calls = 0
    val cache = newCache {
      calls++
      release.await()
      Any()
    }
    val provider = cache.provider<Any>(0)
    val initializer = async(start = CoroutineStart.UNDISPATCHED) { provider() }
    val waiter = async(start = CoroutineStart.UNDISPATCHED) { cache.provider<Any>(0)() }
    assertFalse(waiter.isCompleted)
    assertEquals(1, calls)
    release.complete(Unit)

    val value = initializer.await()
    assertSame(value, waiter.await())
    assertSame(value, provider())
    assertSame(provider, cache.provider<Any>(0))
    assertEquals(1, calls)
  }

  @Test
  fun `a waiting lazy retries the same provider after cancellation and caches null`() = runTest {
    var attempts = 0
    val cache = newCache {
      if (++attempts == 1) {
        awaitCancellation()
      }

      null
    }
    val provider = cache.provider<String?>(0)
    val lazy = SuspendDoubleCheck.lazy(cache.provider<String?>(0))
    assertSame<Any>(provider, lazy)
    assertEquals(0, attempts)

    val initializer = launch(start = CoroutineStart.UNDISPATCHED) { provider() }
    val waiter = async(start = CoroutineStart.UNDISPATCHED) { lazy.await() }
    assertFalse(waiter.isCompleted)
    assertFalse(lazy.isInitialized())
    initializer.cancelAndJoin()

    assertNull(waiter.await())
    assertTrue(lazy.isInitialized())
    assertSame(provider, cache.provider<String?>(0))
    assertNull(provider())
    assertEquals(2, attempts)
  }

  @Test
  fun `one ID can initialize another and cache null across suspension`() = runTest {
    val calls = mutableListOf<Int>()
    val cache =
      newCache(size = 3) { id ->
        calls += id
        yield()
        when (id) {
          0 -> listOf(get<String?>(2))
          2 -> null
          else -> error("Unexpected ID $id")
        }
      }

    val first = cache.get<List<String?>>(0)
    assertEquals(listOf(null), first)
    assertSame(first, cache.get(0))
    assertNull(cache.get<String?>(2))
    assertEquals(listOf(0, 2), calls)
  }

  @Test
  fun `a cached switching provider is returned without invoking it`() = runTest {
    val provider = SuspendDoubleCheck.switchingProvider<Any>({ error("Invoked") }, 0)
    val cache = newCache { provider }

    assertSame(provider, cache.get(0))
    assertSame(provider, cache.get(0))
  }

  @Test
  fun `a failed initialization retries the same ID`() = runTest {
    val calls = mutableListOf<Int>()
    val cache =
      newCache(size = 2) { id ->
        calls += id
        yield()
        if (calls.size == 1) {
          throw UnsupportedOperationException()
        }

        Any()
      }

    assertFailsWith<UnsupportedOperationException> { cache.get<Any>(1) }
    assertSame(cache.get<Any>(1), cache.get(1))
    assertEquals(listOf(1, 1), calls)
  }

  @Test
  fun `a binding cannot request itself from a child coroutine`() = runTest {
    val cache = newCache { id -> coroutineScope { async { get<Any>(id) }.await() } }

    assertFailsWith<IllegalStateException> { cache.get<Any>(0) }
  }

  @Test
  fun `a cycle through another ID fails and both IDs can retry`() = runTest {
    var recurse = true
    val cache =
      newCache(size = 2) { id ->
        if (recurse) {
          get<Int>(1 - id)
        } else {
          id
        }
      }

    assertFailsWith<IllegalStateException> { cache.get<Int>(0) }
    recurse = false
    assertEquals(0, cache.get(0))
    assertEquals(1, cache.get(1))
  }

  @Test
  fun `cancelling a waiter leaves the initializer free to publish its result`() = runTest {
    val release = CompletableDeferred<Unit>()
    var attempts = 0
    val cache = newCache {
      attempts++
      release.await()
      Any()
    }
    val initializer = async(start = CoroutineStart.UNDISPATCHED) { cache.get<Any>(0) }
    val waiter = launch(start = CoroutineStart.UNDISPATCHED) { cache.get<Any>(0) }

    assertFalse(waiter.isCompleted)
    waiter.cancelAndJoin()
    release.complete(Unit)

    assertSame(initializer.await(), cache.get(0))
    assertEquals(1, attempts)
  }

  @Test
  fun `a waiter retries after the initializer throws`() = runTest {
    val release = CompletableDeferred<Unit>()
    var attempts = 0
    val cache = newCache {
      if (++attempts == 1) {
        release.await()
        throw UnsupportedOperationException()
      }

      Any()
    }
    val initializer =
      launch(start = CoroutineStart.UNDISPATCHED) {
        assertFailsWith<UnsupportedOperationException> { cache.get<Any>(0) }
      }
    val waiter = async(start = CoroutineStart.UNDISPATCHED) { cache.get<Any>(0) }

    assertFalse(waiter.isCompleted)
    release.complete(Unit)
    initializer.join()

    assertSame(waiter.await(), cache.get(0))
    assertEquals(2, attempts)
  }

  @Test
  fun `a waiter retries after the initializer is cancelled`() = runTest {
    var attempts = 0
    val cache = newCache {
      if (++attempts == 1) {
        awaitCancellation()
      }

      Any()
    }
    val initializer = launch(start = CoroutineStart.UNDISPATCHED) { cache.get<Any>(0) }
    val waiter = async(start = CoroutineStart.UNDISPATCHED) { cache.get<Any>(0) }

    assertFalse(waiter.isCompleted)
    initializer.cancelAndJoin()

    assertSame(waiter.await(), cache.get(0))
    assertEquals(2, attempts)
  }

  @Test
  fun `a child that inherited a cancelled attempt's marker can retry the same slot`() = runTest {
    val inherited = CompletableDeferred<CoroutineContext>()
    val cache = newCache {
      if (inherited.complete(currentCoroutineContext().minusKey(Job))) {
        awaitCancellation()
      }

      Any()
    }
    val initializer = launch { cache.get<Any>(0) }
    val context = inherited.await()
    initializer.cancelAndJoin()

    val retry = async(context) { cache.get<Any>(0) }
    assertSame(retry.await(), cache.get(0))
  }

  @Test
  fun `the cache waits for child coroutines before publishing a result`() = runTest {
    val started = CompletableDeferred<Unit>()
    val expected = Any()
    val cache = newCache {
      if (started.isCompleted) {
        return@newCache expected
      }

      CoroutineScope(currentCoroutineContext()).launch {
        started.complete(Unit)
        awaitCancellation()
      }

      Any()
    }
    val initializer = launch { cache.get<Any>(0) }
    started.await()

    val waiter = async(start = CoroutineStart.UNDISPATCHED) { cache.get<Any>(0) }
    assertFalse(waiter.isCompleted)
    initializer.cancelAndJoin()

    assertSame(expected, waiter.await())
    assertSame(expected, cache.get(0))
  }

  /** A binding can resolve other slots in its own cache. */
  private fun newCache(
    size: Int = 1,
    create: suspend SuspendIndexedBindingCache.(Int) -> Any?,
  ): SuspendIndexedBindingCache {
    lateinit var cache: SuspendIndexedBindingCache
    cache = SuspendIndexedBindingCache({ id -> cache.create(id) }, size)
    return cache
  }
}
