// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler

import com.google.common.truth.Truth.assertThat
import dev.zacsweers.metro.compiler.compat.KotlinToolingVersion
import org.junit.Test

class HeaderModeVersionsTest {
  @Test
  fun olderCompilersDoNotSupportHeaders() {
    for (version in listOf(null, "2.3.0", "2.3.10")) {
      val compiler = version?.let(::KotlinToolingVersion)
      assertThat(kotlinVersionSupportsHeaderModeFlag(compiler)).isFalse()
    }
  }

  @Test
  fun headerCompilersExposeTheAnalysisFlag() {
    val versions = listOf("2.3.20-Beta1", "2.3.20", "2.4.0-dev-2124", "2.4.20-dev-6138", "2.5.0")

    for (version in versions) {
      assertThat(kotlinVersionSupportsHeaderModeFlag(KotlinToolingVersion(version))).isTrue()
    }
  }
}
