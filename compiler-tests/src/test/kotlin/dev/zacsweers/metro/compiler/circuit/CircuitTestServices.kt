// Copyright (C) 2025 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.circuit

import dev.zacsweers.metro.compiler.MetroDirectives
import dev.zacsweers.metro.compiler.circuit
import org.jetbrains.kotlin.compiler.plugin.devkit.services.configureTestDataLibrary
import org.jetbrains.kotlin.test.builders.TestConfigurationBuilder

fun TestConfigurationBuilder.configureCircuit() {
  configureTestDataLibrary(circuit) { MetroDirectives.ENABLE_CIRCUIT in it.directives }
}
