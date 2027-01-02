// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
@file:OptIn(ExperimentalMetroCoroutinesApi::class)

package dev.zacsweers.metro.internal

import dev.zacsweers.metro.ExperimentalMetroCoroutinesApi
import dev.zacsweers.metro.SuspendProvider
import dev.zacsweers.metro.racetest.lincheckRelaxedMemoryTest
import dev.zacsweers.metro.racetest.raceSuspendingReads
import dev.zacsweers.metro.suspendLazy
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Checks that a value read without the mutex arrives whole.
 *
 * The other Lincheck tests assume that a read always sees the latest write. They pass whether or
 * not a field is `@Volatile`. These run under a model of the Java memory model, where a reader that
 * gets an object through a plain field can see the object before the values of its fields.
 *
 * Each test covers the `@Volatile` fields that its class reads outside a lock. Removing one makes a
 * reader see [Box.value] as 0, or get the uninitialized marker back.
 *
 * `SuspendDoubleCheckInitialization.owner` isn't covered. No scenario here behaves differently
 * without its `@Volatile`.
 */
class SuspendVolatilePublicationLincheckTest {
  /** Covers `MemoizingSuspendProvider._value`. */
  @Test
  fun `suspend double check readers get a whole value`() = lincheckRelaxedMemoryTest {
    val lazy = SuspendDoubleCheck.lazy(SuspendProvider<Any> { Box(42) })

    val seen = raceSuspendingReads({ valueOf(lazy.await()) }, { valueOf(lazy.await()) })

    assertEquals(42, seen[0])
    assertEquals(42, seen[1])
  }

  /** Covers the JVM `SafePublicationSuspendLazy` and its `initializer` field. */
  @Test
  fun `publication lazy readers get a whole value`() = lincheckRelaxedMemoryTest {
    val lazy = suspendLazy<Any>(LazyThreadSafetyMode.PUBLICATION) { Box(42) }

    val seen = raceSuspendingReads({ valueOf(lazy.await()) }, { valueOf(lazy.await()) })

    assertEquals(42, seen[0])
    assertEquals(42, seen[1])
  }

  /** Covers `AtomicSafePublicationSuspendLazy.initializer`, which native uses. */
  @Test
  fun `atomic publication lazy readers get a whole value`() = lincheckRelaxedMemoryTest {
    val lazy = AtomicSafePublicationSuspendLazy<Any> { Box(42) }

    val seen = raceSuspendingReads({ valueOf(lazy.await()) }, { valueOf(lazy.await()) })

    assertEquals(42, seen[0])
    assertEquals(42, seen[1])
  }

  /** The cache keeps its values in an atomic array, which has to publish them the same way. */
  @Test
  fun `suspend indexed cache readers get a whole value`() = lincheckRelaxedMemoryTest {
    val cache = SuspendIndexedBindingCache(SuspendSwitchingProvider { Box(42) }, size = 1)

    val seen = raceSuspendingReads({ valueOf(cache.get<Any>(0)) }, { valueOf(cache.get<Any>(0)) })

    assertEquals(42, seen[0])
    assertEquals(42, seen[1])
  }
}

/** [value] is a `var` because a `val` compiles to a final field, which Java publishes safely. */
private class Box(var value: Int)

/** Returns the box's value, or -1 for anything that isn't a box, like the uninitialized marker. */
private fun valueOf(provided: Any?): Int =
  if (provided is Box) {
    provided.value
  } else {
    -1
  }
