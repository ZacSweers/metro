// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.compat

import com.google.common.truth.Truth.assertThat
import kotlin.test.Test
import org.jetbrains.kotlin.tooling.core.KotlinToolingVersion

class CompilerVersionAliasesTest {

  @Test
  fun `no alias returns original version`() {
    val version = KotlinToolingVersion("2.3.0")
    val resolved = CompilerVersionAliases.map(version)
    assertThat(resolved).isEqualTo(version)
  }
}
