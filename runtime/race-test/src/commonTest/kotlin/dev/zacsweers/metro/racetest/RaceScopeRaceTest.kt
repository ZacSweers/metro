// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.racetest

import kotlin.concurrent.atomics.AtomicInt
import kotlin.concurrent.atomics.incrementAndFetch
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Checks the DSL itself on every platform, in whichever mode the platform runs it. */
class RaceScopeRaceTest {
  @Test
  fun `results come back in racer order`() = raceTest {
    assertEquals(listOf("a", "b", "c"), race({ "a" }, { "b" }, { "c" }))
  }

  @Test
  fun `indexed racers get their own index`() = raceTest {
    assertEquals(listOf(0, 1, 2), race(3) { index -> index })
  }

  @Test
  fun `a racer failure is rethrown to the scenario`() = raceTest {
    val failure = assertFailsWith<IllegalStateException> { race({ error("boom") }, { 1 }) }
    assertEquals("boom", failure.message)
  }

  @Test
  fun `racers see state that the scenario built`() = raceTest {
    val counter = AtomicInt(0)
    race(3) { counter.incrementAndFetch() }
    assertEquals(3, counter.load())
  }

  @Test
  fun `suspending racers can share a mutex`() = raceTest {
    val mutex = Mutex()
    var count = 0
    val results = raceSuspending(3) { index -> mutex.withLock { count++ }.let { index } }
    assertEquals(listOf(0, 1, 2), results)
    assertEquals(3, count)
  }

  @Test
  fun `a suspending racer failure is rethrown to the scenario`() = raceTest {
    val failure =
      assertFailsWith<IllegalStateException> { raceSuspending({ error("boom") }, { 1 }) }
    assertEquals("boom", failure.message)
  }
}
