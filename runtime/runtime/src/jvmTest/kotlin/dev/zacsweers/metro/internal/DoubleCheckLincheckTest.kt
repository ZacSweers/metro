// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.internal

import dev.zacsweers.metro.Provider
import dev.zacsweers.metro.racetest.lincheckOperationsTest
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import org.jetbrains.lincheck.datastructures.Operation

/**
 * Checks [DoubleCheck] against random mixes of its operations.
 *
 * Each provision returns its own number. One at a time, every read returns 1. A second provision in
 * any schedule would hand some reader a 2, which no one-at-a-time order explains.
 */
class DoubleCheckLincheckTest {
  private val provisions = AtomicInteger(0)
  private val lazy = DoubleCheck.lazy(Provider { provisions.incrementAndGet() })

  @Operation fun value(): Int = lazy.value

  @Operation fun isInitialized(): Boolean = lazy.isInitialized()

  @Test fun operationsAreLinearizable() = lincheckOperationsTest(this::class)
}
