// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.internal

import dev.zacsweers.metro.racetest.lincheckOperationsTest
import java.util.concurrent.atomic.AtomicIntegerArray
import kotlin.test.Test
import org.jetbrains.lincheck.datastructures.IntGen
import org.jetbrains.lincheck.datastructures.Operation
import org.jetbrains.lincheck.datastructures.Param

/**
 * Checks [IndexedBindingCache] against random mixes of reads across four slots.
 *
 * Each dispatch returns its slot's ID and the number of the dispatch. One at a time, every read of
 * slot 2 returns `2:1`. A slot that dispatched twice would hand some reader `2:2`.
 *
 * The compiler assigns each slot to [IndexedBindingCache.get] or to [IndexedBindingCache.provider].
 * Slots 0 and 1 are value slots here, and slots 2 and 3 are provider slots.
 */
@Param(name = "offset", gen = IntGen::class, conf = "0:1")
class IndexedBindingCacheLincheckTest {
  private val dispatches = AtomicIntegerArray(SLOTS)
  private val dispatcher = SwitchingProvider { id -> "$id:${dispatches.incrementAndGet(id)}" }
  private val cache = IndexedBindingCache(dispatcher, SLOTS)

  @Operation fun get(@Param(name = "offset") offset: Int): String = cache.get(offset)

  @Operation
  fun provide(@Param(name = "offset") offset: Int): String =
    cache.provider<String>(FIRST_PROVIDER_SLOT + offset)()

  @Test fun operationsAreLinearizable() = lincheckOperationsTest(this::class)

  private companion object {
    const val SLOTS = 4
    const val FIRST_PROVIDER_SLOT = 2
  }
}
