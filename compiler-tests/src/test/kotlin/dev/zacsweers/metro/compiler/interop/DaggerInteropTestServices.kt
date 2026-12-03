// Copyright (C) 2025 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.interop

import dev.zacsweers.metro.compiler.MetroDirectives
import dev.zacsweers.metro.compiler.dagger
import dev.zacsweers.metro.compiler.daggerInterop
import org.jetbrains.kotlin.compiler.plugin.devkit.services.configureTestDataLibrary
import org.jetbrains.kotlin.test.builders.TestConfigurationBuilder

fun TestConfigurationBuilder.configureDaggerInterop() {
  configureTestDataLibrary(daggerInterop) { MetroDirectives.enableDaggerInterop(it.directives) }
  configureTestDataLibrary(dagger) { MetroDirectives.WITH_HILT in it.directives }
}
