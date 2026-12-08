// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.test

import org.jetbrains.kotlin.compiler.plugin.devkit.services.TEST_COMPILER_VERSION
import org.jetbrains.kotlin.tooling.core.toKotlinVersion

val COMPILER_VERSION = TEST_COMPILER_VERSION.toKotlinVersion()
