// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler

/** Which scoped bindings can share an array when switching providers are enabled. */
public enum class IndexedBindingCacheMode {
  /** Keep a provider field for each scoped binding. */
  NONE,

  /** Cache scoped values in the array when no caller needs a provider for that binding. */
  VALUE_ONLY,

  /** Also cache providers on first use. Direct reads of those bindings call the same provider. */
  ALL;

  internal val cliValue: String
    get() = name.lowercase()

  internal companion object {
    fun parse(value: String): IndexedBindingCacheMode {
      val name = value.trim().uppercase()
      return requireNotNull(entries.firstOrNull { it.name == name }) {
        "Unknown indexed-binding-cache value '$value'. Expected one of ${entries.joinToString { it.cliValue }}."
      }
    }
  }
}
