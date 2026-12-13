// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.ir

import com.google.common.truth.Truth.assertThat
import dev.zacsweers.metro.compiler.MetroOptions
import kotlin.test.fail
import org.jetbrains.kotlin.platform.js.JsPlatforms
import org.jetbrains.kotlin.platform.jvm.JvmPlatforms
import org.jetbrains.kotlin.platform.konan.NativePlatforms
import org.jetbrains.kotlin.platform.wasm.WasmPlatforms
import org.junit.Test

class IrTest {

  private fun klibOptions(enabled: Boolean): MetroOptions =
    MetroOptions.builder().enableKlibParamsCheck(enabled).build()

  // region shouldCheckSignatureCarrierParamMismatches tests

  @Test
  fun `signature carrier mismatch check returns false when enableKlibParamsCheck is false`() {
    val options = klibOptions(enabled = false)

    // Should return false regardless of platform when the option is disabled
    assertThat(
        shouldCheckSignatureCarrierParamMismatches(options, JvmPlatforms.defaultJvmPlatform) {
          true
        },
      )
      .isFalse()
    assertThat(
        shouldCheckSignatureCarrierParamMismatches(
          options,
          NativePlatforms.unspecifiedNativePlatform,
        ) {
          true
        },
      )
      .isFalse()
    assertThat(
        shouldCheckSignatureCarrierParamMismatches(options, JsPlatforms.defaultJsPlatform) { true },
      )
      .isFalse()
    assertThat(shouldCheckSignatureCarrierParamMismatches(options, WasmPlatforms.Default) { true })
      .isFalse()
    assertThat(shouldCheckSignatureCarrierParamMismatches(options, null) { true }).isFalse()
  }

  @Test
  fun `signature carrier mismatch check returns true for Native platform when enabled`() {
    val options = klibOptions(enabled = true)

    assertThat(
        shouldCheckSignatureCarrierParamMismatches(
          options,
          NativePlatforms.unspecifiedNativePlatform,
        ) {
          false
        },
      )
      .isTrue()
  }

  @Test
  fun `signature carrier mismatch check returns true for JS platform when enabled`() {
    val options = klibOptions(enabled = true)

    assertThat(
        shouldCheckSignatureCarrierParamMismatches(options, JsPlatforms.defaultJsPlatform) {
          false
        },
      )
      .isTrue()
  }

  @Test
  fun `signature carrier mismatch check returns true for Wasm platform when enabled`() {
    val options = klibOptions(enabled = true)

    assertThat(shouldCheckSignatureCarrierParamMismatches(options, WasmPlatforms.Default) { false })
      .isTrue()
  }

  @Test
  fun `signature carrier mismatch check returns true for JVM metadata annotations`() {
    val options = klibOptions(enabled = true)

    assertThat(
        shouldCheckSignatureCarrierParamMismatches(options, JvmPlatforms.defaultJvmPlatform) {
          true
        },
      )
      .isTrue()
  }

  @Test
  fun `signature carrier mismatch check returns false without JVM metadata annotations`() {
    val options = klibOptions(enabled = true)

    assertThat(
        shouldCheckSignatureCarrierParamMismatches(options, JvmPlatforms.defaultJvmPlatform) {
          false
        },
      )
      .isFalse()
  }

  @Test
  fun `signature carrier mismatch check returns false for null platform`() {
    val options = klibOptions(enabled = true)

    assertThat(shouldCheckSignatureCarrierParamMismatches(options, null) { true }).isFalse()
  }

  @Suppress("RETURN_VALUE_NOT_USED")
  @Test
  fun `signature carrier mismatch check lambda is only called for JVM platform`() {
    val options = klibOptions(enabled = true)

    // Native
    shouldCheckSignatureCarrierParamMismatches(
      options,
      NativePlatforms.unspecifiedNativePlatform,
    ) {
      fail("Should not be called")
    }

    // JS
    shouldCheckSignatureCarrierParamMismatches(options, JsPlatforms.defaultJsPlatform) {
      fail("Should not be called")
    }

    // Wasm
    shouldCheckSignatureCarrierParamMismatches(options, WasmPlatforms.Default) {
      fail("Should not be called")
    }

    // JVM - lambda should be called
    var lambdaCalled = false
    shouldCheckSignatureCarrierParamMismatches(options, JvmPlatforms.defaultJvmPlatform) {
      lambdaCalled = true
      false
    }
    assertThat(lambdaCalled).isTrue()
  }

  // endregion
}
