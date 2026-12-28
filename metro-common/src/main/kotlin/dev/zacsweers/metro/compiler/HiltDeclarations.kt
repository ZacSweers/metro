// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler

/** Names shared by compiler discovery and Gradle's hidden dependency check. */
public object HiltDeclarations {
  public const val WRAPPER_PREFIX: String = "HiltWrapper_"

  public fun wrapperName(relativeName: String): String =
    WRAPPER_PREFIX + relativeName.replace('.', '_')

  public fun markerName(canonicalName: String): String = "_" + canonicalName.replace('.', '_')

  /**
   * Hilt can generate a public wrapper when a declaration becomes non-public. Each dot could be the
   * package boundary, even when the declaration isn't on the compile classpath yet.
   */
  public fun candidates(declarations: Set<String>): Set<String> = buildSet {
    for (name in declarations) {
      add(name)

      for (index in name.indices) {
        if (name[index] == '.') {
          add(name.substring(0, index + 1) + wrapperName(name.substring(index + 1)))
        }
      }
    }
  }
}
