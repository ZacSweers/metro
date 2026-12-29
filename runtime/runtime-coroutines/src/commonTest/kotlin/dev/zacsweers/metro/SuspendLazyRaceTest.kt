// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
@file:OptIn(ExperimentalMetroCoroutinesApi::class)

package dev.zacsweers.metro

import dev.zacsweers.metro.internal.AtomicSafePublicationSuspendLazy
import dev.zacsweers.metro.racetest.RaceScope
import dev.zacsweers.metro.racetest.raceTest
import kotlin.concurrent.atomics.AtomicInt
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.concurrent.atomics.incrementAndFetch
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** Races callers of the lazies that [suspendLazy] returns for its thread-safe modes. */
@OptIn(ExperimentalAtomicApi::class)
class SuspendLazyRaceTest {
  @Test
  fun synchronizedModeRunsOneInitializer() = raceTest {
    val initializations = AtomicInt(0)
    val lazy = suspendLazy {
      initializations.incrementAndFetch()
      Any()
    }

    val values = raceSuspending(3) { lazy.await() }

    assertEquals(1, initializations.load())
    for (value in values) {
      assertSame(values[0], value)
    }
  }

  /** The platform's publication lazy. JVM builds it on a field updater. */
  @Test
  fun publicationModePublishesOneValue() = raceTest {
    assertPublishesOneValue { initializer ->
      suspendLazy(LazyThreadSafetyMode.PUBLICATION, initializer)
    }
  }

  /** Native's publication lazy, which is common code so that it runs on every platform here. */
  @Test
  fun atomicPublicationLazyPublishesOneValue() = raceTest {
    assertPublishesOneValue { initializer -> AtomicSafePublicationSuspendLazy(initializer) }
  }

  /**
   * Publication mode lets initializers overlap. Every caller still has to return the one value that
   * was published, including a caller whose own initializer lost.
   */
  private fun RaceScope.assertPublishesOneValue(
    newLazy: (initializer: suspend () -> Any) -> SuspendLazy<Any>,
  ) {
    val initializations = AtomicInt(0)
    val lazy = newLazy {
      initializations.incrementAndFetch()
      Any()
    }

    val values = raceSuspending(3) { lazy.await() }

    for (value in values) {
      assertSame(values[0], value)
    }
    assertTrue(lazy.isInitialized())

    val initializationCount = initializations.load()
    assertTrue(initializationCount in 1..values.size, "Initialized $initializationCount times")

    // The published value is final, and reading it doesn't run the initializer again.
    assertSame(values[0], runSuspending { lazy.await() })
    assertEquals(initializationCount, initializations.load())
  }
}
