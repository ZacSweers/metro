// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.internal

import dev.zacsweers.metro.Provider
import java.lang.reflect.Modifier
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DoubleCheckDelegateTest {
  @Test
  fun `ordinary cache releases its typed provider after initialization`() {
    val provider = Provider { Any() }
    assertDelegateReleased(DoubleCheck.provider(provider), provider, Provider::class.java)
  }

  @Test
  fun `switching cache releases its typed dispatcher after caching null`() {
    val dispatcher = SwitchingProvider { null }
    val cache = DoubleCheck.switchingProvider<Any?>(dispatcher, 0)
    assertDelegateReleased(cache, dispatcher, SwitchingProvider::class.java)
  }

  /** R8 uses the field's declared type to inline the delegate call. */
  private fun assertDelegateReleased(cache: Provider<*>, delegate: Any, expectedType: Class<*>) {
    val field =
      generateSequence<Class<*>>(cache.javaClass) { it.superclass }
        .flatMap { it.declaredFields.asSequence() }
        .filterNot { Modifier.isStatic(it.modifiers) }
        .single {
          it.isAccessible = true
          it.get(cache) === delegate
        }

    assertEquals(expectedType, field.type)
    cache()
    assertNull(field.get(cache))
  }
}
