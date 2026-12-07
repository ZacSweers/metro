// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.ir

import com.google.common.truth.Truth.assertThat
import dev.zacsweers.metro.compiler.compat.CompatContext
import dev.zacsweers.metro.compiler.compat.CompilerVersionAliases
import dev.zacsweers.metro.compiler.compat.KotlinToolingVersion
import dev.zacsweers.metro.compiler.compat.supportsAnnotationArgumentInvalidation
import dev.zacsweers.metro.compiler.compat.supportsAutomaticDeclarationFinderTracking
import dev.zacsweers.metro.compiler.compat.supportsIrGeneratedClasses
import org.jetbrains.kotlin.config.KotlinCompilerVersion
import org.junit.Test

class IcCapabilitiesBoundaryTest {
  @Test
  fun `compat capabilities match their compiler boundaries`() {
    val compilerVersion =
      CompilerVersionAliases.map(KotlinToolingVersion(KotlinCompilerVersion.getVersion()!!))
    val context = CompatContext

    assertThat(supportsAutomaticDeclarationFinderTracking)
      .isEqualTo(compilerVersion >= KotlinToolingVersion("2.3.20"))
    assertThat(supportsAnnotationArgumentInvalidation)
      .isEqualTo(compilerVersion >= KotlinToolingVersion("2.4.0"))
    assertThat(supportsIrGeneratedClasses)
      .isEqualTo(compilerVersion >= KotlinToolingVersion("2.4.20-dev-6138"))
  }
}
