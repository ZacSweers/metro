// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler

import com.google.common.truth.Truth.assertThat
import dev.zacsweers.metro.compiler.compat.KotlinToolingVersion
import org.junit.Test

class KotlinVersionCompatibilityTest : MetroCompilerTest() {
  private val supportedVersions = listOf("2.3.0", "2.4.0", "2.5.0")

  @Test
  fun `supported versions in the known range produce no warning`() {
    assertThat(warningFor("2.3.0")).isNull()
    assertThat(warningFor("2.4.10")).isNull()
    assertThat(warningFor("2.5.0")).isNull()
  }

  @Test
  fun `versions older than the supported range ask to upgrade Kotlin`() {
    val warning = warningFor("2.2.21")

    assertThat(warning).contains("requires Kotlin 2.3.0 or later")
    assertThat(warning).contains("this build uses '2.2.21'")
    assertThat(warning).contains("Supported Kotlin versions: 2.3.0 - 2.5.0")
    assertThat(warning).contains("enable-kotlin-version-compatibility-checks=false")
  }

  @Test
  fun `versions newer than the supported range list the known versions`() {
    val warning = warningFor("2.6.0")

    assertThat(warning).contains("unrecognized Kotlin version '2.6.0'")
    assertThat(warning).contains(supportedVersions.toString())
    assertThat(warning).contains("enable-kotlin-version-compatibility-checks=false")
  }

  @Test
  fun `supported compiler version compiles without a compatibility warning`() {
    compile(metroSource()) {
      assertThat(messages).doesNotContain("enable-kotlin-version-compatibility-checks")
    }
  }

  @Test
  fun `too old compiler version reports a compatibility warning`() {
    val options = optionsBuilder.apply { compilerVersion = "2.2.0" }

    compile(metroSource(), optionsBuilder = options) {
      assertThat(messages).contains("requires Kotlin")
      assertThat(messages).contains("2.2.0")
      assertThat(messages).contains("enable-kotlin-version-compatibility-checks=false")
    }
  }

  @Test
  fun `newer compiler version reports an unrecognized compatibility warning`() {
    val options = optionsBuilder.apply { compilerVersion = "2.9.0" }

    compile(metroSource(), optionsBuilder = options) {
      assertThat(messages).contains("unrecognized Kotlin version '2.9.0'")
      assertThat(messages).contains("enable-kotlin-version-compatibility-checks=false")
    }
  }

  @Test
  fun `compatibility warning can be disabled`() {
    val options = optionsBuilder.apply {
      compilerVersion = "2.2.0"
      enableKotlinVersionCompatibilityChecks = false
    }

    compile(metroSource(), optionsBuilder = options) {
      assertThat(messages).doesNotContain("enable-kotlin-version-compatibility-checks")
      assertThat(messages).doesNotContain("requires Kotlin")
    }
  }

  private fun warningFor(version: String): String? {
    return kotlinVersionCompatibilityWarning(
      compilerVersion = KotlinToolingVersion(version),
      metroVersion = "1.7.0",
      supportedVersions = supportedVersions,
    )
  }

  private fun metroSource() =
    source(
      """
      @Inject class Box<T>(val value: T)
      @DependencyGraph interface AppGraph {
        val box: Box<String>
        @Provides fun value(): String = "OK"
      }
      """
        .trimIndent(),
    )
}
