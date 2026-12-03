// Copyright (C) 2025 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler

import org.jetbrains.kotlin.compiler.plugin.devkit.services.configureTestDataLibrary
import org.jetbrains.kotlin.test.TargetBackend
import org.jetbrains.kotlin.test.builders.TestConfigurationBuilder
import org.jetbrains.kotlin.test.services.TestServices
import org.jetbrains.kotlin.test.services.defaultsProvider

internal fun TestServices.isJsBackend(): Boolean {
  val targetBackend = defaultsProvider.targetBackend
  return targetBackend == TargetBackend.JS_IR || targetBackend == TargetBackend.JS_IR_ES6
}

internal fun TestServices.isJvmBackend(): Boolean {
  val targetBackend = defaultsProvider.targetBackend ?: return true
  return targetBackend.isTransitivelyCompatibleWith(TargetBackend.JVM)
}

fun TestConfigurationBuilder.configureMetroLibraries() {
  configureTestDataLibrary(runtimeCoroutines) {
    MetroDirectives.includeMetroRuntimeCoroutines(it.directives)
  }
  configureTestDataLibrary(tracing) { MetroDirectives.ENABLE_RUNTIME_TRACING in it.directives }
}
