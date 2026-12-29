// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
@file:OptIn(ExperimentalMetroCoroutinesApi::class)

package dev.zacsweers.metro.internal

import dev.zacsweers.metro.ExperimentalMetroCoroutinesApi
import dev.zacsweers.metro.racetest.lincheckOperationsTest
import dev.zacsweers.metro.racetest.runWithoutSuspending
import java.util.concurrent.atomic.AtomicIntegerArray
import kotlin.test.Test
import org.jetbrains.lincheck.datastructures.IntGen
import org.jetbrains.lincheck.datastructures.Operation
import org.jetbrains.lincheck.datastructures.Param
import org.jetbrains.lincheck.datastructures.Validate

/**
 * Checks [SuspendIndexedBindingCache] against random mixes of reads across four slots.
 *
 * Each dispatch returns its slot's ID and the number of the dispatch. One at a time, every read of
 * slot 2 returns `2:1`. A slot that dispatched twice would hand some reader `2:2`.
 *
 * The compiler assigns each slot to [SuspendIndexedBindingCache.get] or to
 * [SuspendIndexedBindingCache.provider]. Slots 0 and 1 are value slots here, and slots 2 and 3 are
 * provider slots. Lincheck also cancels readers that are suspended on a slot's mutex.
 */
@Param(name = "offset", gen = IntGen::class, conf = "0:1")
class SuspendIndexedBindingCacheLincheckTest {
  private val dispatches = AtomicIntegerArray(SLOTS)
  private val dispatcher = SuspendSwitchingProvider { id ->
    "$id:${dispatches.incrementAndGet(id)}"
  }
  private val cache = SuspendIndexedBindingCache(dispatcher, SLOTS)

  @Operation suspend fun get(@Param(name = "offset") offset: Int): String = cache.get(offset)

  @Operation
  suspend fun provide(@Param(name = "offset") offset: Int): String =
    cache.provider<String>(FIRST_PROVIDER_SLOT + offset)()

  /**
   * Reads every slot once more after the threads finish. A read can't suspend unless a cancelled
   * reader left its slot's mutex locked, and it still has to see the slot's first dispatch.
   */
  @Validate
  fun slotsAreStillReadable() {
    for (id in 0 until SLOTS) {
      val value = runWithoutSuspending {
        if (id < FIRST_PROVIDER_SLOT) {
          cache.get(id)
        } else {
          cache.provider<String>(id)()
        }
      }
      check(value == "$id:1") { "A read of slot $id after the race returned $value." }
    }
  }

  @Test fun operationsAreLinearizable() = lincheckOperationsTest(this::class)

  private companion object {
    const val SLOTS = 4
    const val FIRST_PROVIDER_SLOT = 2
  }
}
