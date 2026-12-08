// Copyright (C) 2025 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.interop

import dev.zacsweers.metro.compiler.MetroDirectives
import dev.zacsweers.metro.compiler.guice
import org.jetbrains.kotlin.compiler.plugin.devkit.services.configureTestDataLibrary
import org.jetbrains.kotlin.test.builders.TestConfigurationBuilder

fun TestConfigurationBuilder.configureGuiceInterop() {
  configureTestDataLibrary(guice) { MetroDirectives.enableGuiceInterop(it.directives) }
}
