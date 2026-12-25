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
    val dispatcher = SuspendSwitchingProvider {
      calls++
      release.await()
      Any()
    }
    val cache = SuspendIndexedBindingCache(dispatcher, size = 1)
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
    val dispatcher = SuspendSwitchingProvider {
      if (++attempts == 1) {
        awaitCancellation()
      }

      null
    }
    val cache = SuspendIndexedBindingCache(dispatcher, size = 1)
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
    lateinit var cache: SuspendIndexedBindingCache
    val dispatcher = SuspendSwitchingProvider { id ->
      calls += id
      yield()
      when (id) {
        0 -> listOf(cache.get<String?>(2))
        2 -> null
        else -> error("Unexpected ID $id")
      }
    }
    cache = SuspendIndexedBindingCache(dispatcher, size = 3)

    val first = cache.get<List<String?>>(0)
    assertEquals(listOf(null), first)
    assertSame(first, cache.get(0))
    assertNull(cache.get<String?>(2))
    assertEquals(listOf(0, 2), calls)
  }

  @Test
  fun `a cached switching provider is returned without invoking it`() = runTest {
    val provider =
      SuspendDoubleCheck.switchingProvider<Any>(SuspendSwitchingProvider { error("Invoked") }, 0)
    val cache = SuspendIndexedBindingCache(SuspendSwitchingProvider { provider }, size = 1)

    assertSame(provider, cache.get(0))
    assertSame(provider, cache.get(0))
  }

  @Test
  fun `a failed initialization retries the same ID`() = runTest {
    val calls = mutableListOf<Int>()
    val dispatcher = SuspendSwitchingProvider { id ->
      calls += id
      yield()
      if (calls.size == 1) {
        throw UnsupportedOperationException()
      }

      Any()
    }
    val cache = SuspendIndexedBindingCache(dispatcher, size = 2)

    assertFailsWith<UnsupportedOperationException> { cache.get<Any>(1) }
    assertSame(cache.get<Any>(1), cache.get(1))
    assertEquals(listOf(1, 1), calls)
  }

  @Test
  fun `a binding cannot request itself from a child coroutine`() = runTest {
    lateinit var cache: SuspendIndexedBindingCache
    val dispatcher = SuspendSwitchingProvider { id ->
      coroutineScope { async { cache.get<Any>(id) }.await() }
    }
    cache = SuspendIndexedBindingCache(dispatcher, size = 1)

    assertFailsWith<IllegalStateException> { cache.get<Any>(0) }
  }

  @Test
  fun `a cycle through another ID fails and both IDs can retry`() = runTest {
    var recurse = true
    lateinit var cache: SuspendIndexedBindingCache
    val dispatcher = SuspendSwitchingProvider { id ->
      if (recurse) {
        cache.get<Int>(1 - id)
      } else {
        id
      }
    }
    cache = SuspendIndexedBindingCache(dispatcher, size = 2)

    assertFailsWith<IllegalStateException> { cache.get<Int>(0) }
    recurse = false
    assertEquals(0, cache.get(0))
    assertEquals(1, cache.get(1))
  }

  @Test
  fun `cancelling a waiter leaves the initializer free to publish its result`() = runTest {
    val release = CompletableDeferred<Unit>()
    var attempts = 0
    val dispatcher = SuspendSwitchingProvider {
      attempts++
      release.await()
      Any()
    }
    val cache = SuspendIndexedBindingCache(dispatcher, size = 1)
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
    val dispatcher = SuspendSwitchingProvider {
      if (++attempts == 1) {
        release.await()
        throw UnsupportedOperationException()
      }

      Any()
    }
    val cache = SuspendIndexedBindingCache(dispatcher, size = 1)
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
    val entered = CompletableDeferred<Unit>()
    val dispatcher = SuspendSwitchingProvider {
      if (entered.complete(Unit)) {
        awaitCancellation()
      }

      Any()
    }
    val cache = SuspendIndexedBindingCache(dispatcher, size = 1)
    val initializer = launch { cache.get<Any>(0) }
    entered.await()

    val waiter = async { cache.get<Any>(0) }
    yield()
    assertFalse(waiter.isCompleted)
    initializer.cancelAndJoin()

    assertSame(waiter.await(), cache.get(0))
  }

  @Test
  fun `a child that inherited a cancelled attempt's marker can retry the same slot`() = runTest {
    val inherited = CompletableDeferred<CoroutineContext>()
    val dispatcher = SuspendSwitchingProvider {
      if (inherited.complete(currentCoroutineContext().minusKey(Job))) {
        awaitCancellation()
      }

      Any()
    }
    val cache = SuspendIndexedBindingCache(dispatcher, size = 1)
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
    val dispatcher = SuspendSwitchingProvider {
      if (started.isCompleted) {
        return@SuspendSwitchingProvider expected
      }

      CoroutineScope(currentCoroutineContext()).launch {
        started.complete(Unit)
        awaitCancellation()
      }

      Any()
    }
    val cache = SuspendIndexedBindingCache(dispatcher, size = 1)
    val initializer = launch { cache.get<Any>(0) }
    started.await()

    val waiter = async { cache.get<Any>(0) }
    yield()
    assertFalse(waiter.isCompleted)
    initializer.cancelAndJoin()

    assertSame(expected, waiter.await())
    assertSame(expected, cache.get(0))
  }
}
