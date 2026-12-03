// Copyright (C) 2025 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.interop

import dev.zacsweers.metro.compiler.MetroDirectives
import dev.zacsweers.metro.compiler.anvil
import dev.zacsweers.metro.compiler.kiAnvil
import org.jetbrains.kotlin.compiler.plugin.devkit.services.configureTestDataLibrary
import org.jetbrains.kotlin.test.builders.TestConfigurationBuilder

fun TestConfigurationBuilder.configureAnvilAnnotations() {
  configureTestDataLibrary(anvil) { MetroDirectives.enableAnvilAnnotations(it.directives) }
  configureTestDataLibrary(kiAnvil) { MetroDirectives.WITH_KI_ANVIL in it.directives }
}
