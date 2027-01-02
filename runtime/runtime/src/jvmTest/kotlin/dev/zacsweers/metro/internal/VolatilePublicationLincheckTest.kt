// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.internal

import dev.zacsweers.metro.Provider
import dev.zacsweers.metro.racetest.lincheckRelaxedMemoryTest
import dev.zacsweers.metro.racetest.raceReads
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Checks that a value read without the lock arrives whole.
 *
 * The other Lincheck tests assume that a read always sees the latest write. They pass whether or
 * not a field is `@Volatile`. These run under a model of the Java memory model, where a reader that
 * gets an object through a plain field can see the object before the values of its fields.
 *
 * Each test covers the `@Volatile` fields that its class reads outside a lock. Removing one makes a
 * reader see [Box.value] as 0, or get the uninitialized marker back.
 */
class VolatilePublicationLincheckTest {
  /** Covers `MemoizingProvider._value`. */
  @Test
  fun `double check readers get a whole value`() = lincheckRelaxedMemoryTest {
    val lazy = DoubleCheck.lazy(Provider<Any> { Box(42) })

    val seen = raceReads({ valueOf(lazy.value) }, { valueOf(lazy.value) })

    assertEquals(42, seen[0])
    assertEquals(42, seen[1])
  }

  /** Covers the two fields of `SingleCheckSwitchingProvider`. */
  @Test
  fun `single check readers get a whole value`() = lincheckRelaxedMemoryTest {
    val provider = SingleCheckSwitchingProvider.provider<Any>(SwitchingProvider { Box(42) }, 0)

    val seen = raceReads({ valueOf(provider()) }, { valueOf(provider()) })

    assertEquals(42, seen[0])
    assertEquals(42, seen[1])
  }

  /** The cache keeps its values in an atomic array, which has to publish them the same way. */
  @Test
  fun `indexed cache readers get a whole value`() = lincheckRelaxedMemoryTest {
    val cache = IndexedBindingCache(SwitchingProvider { Box(42) }, size = 1)

    val seen = raceReads({ valueOf(cache.get<Any>(0)) }, { valueOf(cache.get<Any>(0)) })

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
