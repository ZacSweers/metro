// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.internal

import dev.zacsweers.metro.Provider
import dev.zacsweers.metro.racetest.lincheckOperationsTest
import java.util.concurrent.atomic.AtomicIntegerArray
import kotlin.test.Test
import org.jetbrains.lincheck.datastructures.IntGen
import org.jetbrains.lincheck.datastructures.Operation
import org.jetbrains.lincheck.datastructures.Param

/**
 * Checks the providers from [DoubleCheck.switchingProvider] against random mixes of reads.
 *
 * Two providers share one dispatcher. Each dispatch returns its binding's ID and the number of the
 * dispatch, so every read of binding 1 has to return `1:1`.
 */
@Param(name = "id", gen = IntGen::class, conf = "0:1")
class DoubleCheckSwitchingProviderLincheckTest {
  private val dispatches = AtomicIntegerArray(BINDINGS)
  private val dispatcher = SwitchingProvider { id -> "$id:${dispatches.incrementAndGet(id)}" }
  private val providers: List<Provider<String>> =
    List(BINDINGS) { id -> DoubleCheck.switchingProvider(dispatcher, id) }

  @Operation fun read(@Param(name = "id") id: Int): String = providers[id]()

  @Test fun operationsAreLinearizable() = lincheckOperationsTest(this::class)

  private companion object {
    const val BINDINGS = 2
  }
}
