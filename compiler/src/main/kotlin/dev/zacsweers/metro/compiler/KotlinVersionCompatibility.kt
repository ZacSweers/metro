// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler

import dev.zacsweers.metro.compiler.compat.KotlinToolingVersion

private const val COMPATIBILITY_URL = "https://zacsweers.github.io/metro/latest/compatibility"

/**
 * Returns a warning when [compilerVersion] is outside Metro's supported Kotlin range. Returns null
 * when the version is supported.
 *
 * The range matches the Gradle plugin. A version is supported when it sits between the oldest and
 * newest entries in [supportedVersions], even if that exact version isn't listed.
 */
internal fun kotlinVersionCompatibilityWarning(
  compilerVersion: KotlinToolingVersion,
  metroVersion: String = METRO_VERSION,
  supportedVersions: List<String> = SUPPORTED_KOTLIN_VERSIONS,
): String? {
  if (supportedVersions.isEmpty()) {
    return null
  }

  val supported = supportedVersions.map(::KotlinToolingVersion)
  val minSupported = supported.min()
  val maxSupported = supported.max()
  val isSupported = compilerVersion in minSupported..maxSupported
  if (isSupported) {
    return null
  }

  val disableSolution =
    "You can disable this warning by setting enable-kotlin-version-compatibility-checks=false"
  if (compilerVersion < minSupported) {
    val first = supportedVersions.first()
    val last = supportedVersions.last()
    return "Metro '$metroVersion' requires Kotlin $first or later, but this build uses " +
      "'$compilerVersion'. Please upgrade Kotlin to at least '$first'.\n" +
      "Supported Kotlin versions: $first - $last.\n" +
      "Docs: $COMPATIBILITY_URL\n" +
      "($disableSolution)"
  }

  return "This build uses unrecognized Kotlin version '$compilerVersion'. " +
    "Metro '$metroVersion' supports the following Kotlin versions: $supportedVersions.\n" +
    "If you have any issues, please upgrade Metro (if applicable) or use a supported Kotlin " +
    "version. See $COMPATIBILITY_URL\n" +
    "Docs: $COMPATIBILITY_URL\n" +
    "($disableSolution)"
}
