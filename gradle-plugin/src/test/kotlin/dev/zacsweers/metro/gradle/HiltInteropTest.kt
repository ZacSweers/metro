// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.gradle

import assertk.assertThat
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import dev.zacsweers.metro.gradle.MetroPluginExtension.InteropHandler
import org.gradle.testfixtures.ProjectBuilder
import org.junit.Test

@OptIn(ExperimentalMetroGradleApi::class)
class HiltInteropTest {
  private val interop =
    ProjectBuilder.builder().build().objects.newInstance(InteropHandler::class.java)

  @Test
  fun disablingHiltAlsoDisablesImplicitDaggerInterop() {
    interop.hilt { it.enabled.set(false) }

    assertThat(interop.enableDaggerRuntimeInterop.get()).isFalse()
    assertThat(interop.includeDaggerAnnotations.get()).isFalse()
    assertThat(interop.includeJavaxAnnotations.get()).isFalse()
    assertThat(interop.includeJakartaAnnotations.get()).isFalse()
  }

  @Test
  fun disablingHiltPreservesExplicitDaggerInterop() {
    interop.hilt { it.enabled.set(false) }
    interop.includeDagger()

    assertThat(interop.enableDaggerRuntimeInterop.get()).isTrue()
    assertThat(interop.includeDaggerAnnotations.get()).isTrue()
  }

  @Test
  @Suppress("DEPRECATION")
  fun legacyAnnotationFlagControlsTheSameHiltBlock() {
    interop.hilt {}
    interop.includeDagger()
    assertThat(interop.hilt.enabled.get()).isTrue()

    interop.includeHiltAnnotations.set(false)
    assertThat(interop.hilt.enabled.get()).isFalse()
  }
}
