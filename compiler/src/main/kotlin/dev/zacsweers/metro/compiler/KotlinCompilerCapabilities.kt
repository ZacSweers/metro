// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler

import dev.zacsweers.metro.compiler.compat.KotlinToolingVersion
import dev.zacsweers.metro.compiler.internal.isTopLevelFirGenerationSupported

private val MIN_KOTLIN_IDE_MODE_VERSION = KotlinToolingVersion("2.4.20")

private val MIN_KOTLIN_HEADER_MODE_VERSION = KotlinToolingVersion("2.3.20-Beta1")

/** Minimum Kotlin version on the 2.3.x line that supports JS IC with top-level declarations. */
private val MIN_KOTLIN_2_3_JS_IC = KotlinToolingVersion("2.3.21-RC")

/** Minimum Kotlin dev version on the 2.4.x line that supports JS IC with top-level declarations. */
private val MIN_KOTLIN_2_4_DEV_JS_IC = KotlinToolingVersion("2.4.0-dev-8064")

/**
 * Minimum Kotlin non-dev version on the 2.4.x line that supports JS IC with top-level declarations.
 */
private val MIN_KOTLIN_2_4_JS_IC = KotlinToolingVersion("2.4.0-Beta2")

private val MIN_KOTLIN_OMIT_REDUNDANT_MIRRORS = KotlinToolingVersion("2.4.0")

internal fun kotlinVersionSupportsIdeModeFlag(version: KotlinToolingVersion?): Boolean =
  version != null && version >= MIN_KOTLIN_IDE_MODE_VERSION

internal fun kotlinVersionSupportsHeaderModeFlag(version: KotlinToolingVersion?): Boolean =
  version != null && version >= MIN_KOTLIN_HEADER_MODE_VERSION

internal fun kotlinVersionSupportsOmittingRedundantMirrors(version: KotlinToolingVersion): Boolean {
  return version >= MIN_KOTLIN_OMIT_REDUNDANT_MIRRORS
}

internal fun kotlinVersionSupportsTopLevelFirGen(version: KotlinToolingVersion): Boolean {
  val isDevVersion = version.maturity == KotlinToolingVersion.Maturity.DEV
  return isTopLevelFirGenerationSupported(isDevVersion) { minimumVersion ->
    version >= KotlinToolingVersion(minimumVersion)
  }
}

internal fun kotlinVersionSupportsJsIC(version: KotlinToolingVersion): Boolean {
  if (version.major > 2) {
    return true
  }

  return when (version.minor) {
    in 0..2 -> false
    3 -> version >= MIN_KOTLIN_2_3_JS_IC
    4 ->
      if (version.maturity == KotlinToolingVersion.Maturity.DEV) {
        version >= MIN_KOTLIN_2_4_DEV_JS_IC
      } else {
        version >= MIN_KOTLIN_2_4_JS_IC
      }
    else -> true // 2.5+
  }
}
