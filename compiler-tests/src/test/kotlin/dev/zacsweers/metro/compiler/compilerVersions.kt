// Copyright (C) 2025 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler

import org.jetbrains.kotlin.compiler.plugin.devkit.services.TEST_COMPILER_VERSION
import org.jetbrains.kotlin.tooling.core.KotlinToolingVersion
import org.jetbrains.kotlin.tooling.core.toKotlinVersion

/** First compiler that supports generating metadata-visible hidden classes in IR. */
internal val MIN_IR_CLASS_GENERATION_VERSION = KotlinToolingVersion("2.4.20-dev-6138")

/**
 * True if the Kotlin compiler we're testing against still emits diagnostic / IR dump goldens with
 * the legacy `.fir.` infix (e.g. `<name>.fir.diag.txt`). KT-85292 dropped that infix in Kotlin
 * 2.4.20 as part of the K1 removal effort.
 *
 * Drives the diagnostic-handler shim wired in by [AbstractDiagnosticTest]. Once Metro's floor moves
 * to 2.4.20+, this constant, the two `Metro*DiagnosticsHandler` classes, and the inline configure
 * path can all be deleted.
 */
internal val NEEDS_LEGACY_GOLDEN_NAMING: Boolean =
  TEST_COMPILER_VERSION.toKotlinVersion() < KotlinVersion(2, 4, 20)
