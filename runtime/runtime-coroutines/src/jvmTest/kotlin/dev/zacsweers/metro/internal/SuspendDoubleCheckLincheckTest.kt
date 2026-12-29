// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
@file:OptIn(ExperimentalMetroCoroutinesApi::class)

package dev.zacsweers.metro.internal

import dev.zacsweers.metro.ExperimentalMetroCoroutinesApi
import dev.zacsweers.metro.SuspendProvider
import dev.zacsweers.metro.racetest.lincheckOperationsTest
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import org.jetbrains.lincheck.datastructures.Operation

/**
 * Checks [SuspendDoubleCheck] against random mixes of its operations.
 *
 * Each initialization returns its own number. One at a time, every `await()` returns 1. A second
 * initialization in any schedule would hand some caller a 2.
 *
 * Lincheck also cancels callers that are suspended on the mutex. The callers after a cancelled one
 * still have to get 1, which they can't if the cancellation leaves the mutex locked.
 */
class SuspendDoubleCheckLincheckTest {
  private val initializations = AtomicInteger(0)
  private val lazy = SuspendDoubleCheck.lazy(SuspendProvider { initializations.incrementAndGet() })

  @Operation suspend fun await(): Int = lazy.await()

  @Operation fun isInitialized(): Boolean = lazy.isInitialized()

  @Test fun operationsAreLinearizable() = lincheckOperationsTest(this::class)
}
