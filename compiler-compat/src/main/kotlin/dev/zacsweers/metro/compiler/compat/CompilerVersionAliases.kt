// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.compat

import org.jetbrains.kotlin.compiler.plugin.devkit.CompilerVersionAliases as DevKitCompilerVersionAliases
import org.jetbrains.kotlin.compiler.plugin.devkit.CompilerVersionAliases.ideBranchPoint
import org.jetbrains.kotlin.tooling.core.KotlinToolingVersion

public object CompilerVersionAliases {
  /**
   * Resolves a compiler version through alias mappings.
   *
   * This is primarily used to map fake IDE compiler versions (e.g., Android Studio canary builds
   * reporting `2.3.255-dev-255`) to their real compiler versions.
   */
  public fun map(
    version: KotlinToolingVersion,
  ): KotlinToolingVersion {
    val mapped = DevKitCompilerVersionAliases.map(version)
    return mapped.ideBranchPoint ?: mapped
  }
}
