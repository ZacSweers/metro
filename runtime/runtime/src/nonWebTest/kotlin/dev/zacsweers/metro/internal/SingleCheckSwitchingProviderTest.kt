// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.internal

import dev.zacsweers.metro.memoizeAsLazy
import kotlin.test.Test
import kotlin.test.assertNotSame
import kotlin.test.assertSame
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout

class SingleCheckSwitchingProviderTest {
  @Test
  fun `concurrent first reads can return different factories and the last publication wins`() =
    runBlocking {
      val started = CompletableDeferred<Unit>()
      val release = CompletableDeferred<Unit>()
      val dispatcher = SwitchingProvider {
        // Hold the first caller inside the switch until the second one has cached its factory.
        if (started.complete(Unit)) {
          runBlocking { withTimeout(10_000) { release.await() } }
        }

        Any()
      }
      val provider = SingleCheckSwitchingProvider.provider<Any>(dispatcher, 0)
      val lazy = provider.memoizeAsLazy()
      val first = async(Dispatchers.Default) { provider() }
      withTimeout(10_000) { started.await() }

      val second = lazy.value
      assertSame(second, provider())
      release.complete(Unit)

      val last = first.await()
      assertNotSame(second, last)
      assertSame(last, provider())

      // The Lazy must keep the first value it returned even if the provider's cache changes.
      assertSame(second, lazy.value)
    }
}
