// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.ir

import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import dev.zacsweers.metro.compiler.symbols.Symbols

/**
 * Caches runtime-tracing availability for this IR compilation.
 *
 * Symbol lookup is relatively cheap, but every generated graph asks whether it should create a
 * `MetroTraceContext`. This keeps that decision consistent without mixing in diagnostic reporting.
 */
@Inject
@SingleIn(IrScope::class)
internal class RuntimeTracingAvailability(symbols: Symbols) {
  val unavailableReason: String? by irLazy {
    when {
      !symbols.options.enableRuntimeTracing -> "Runtime tracing is not enabled."
      !symbols.pluginContext.platform.supportsTracing() ->
        "Runtime tracing is not supported on the given platform (${symbols.pluginContext.platform})."
      symbols.tracer == null -> "androidx.tracing.Tracer is missing from the classpath."
      !symbols.hasTracingRuntime() -> "Metro tracing infra is missing from the classpath."
      else -> null
    }
  }

  fun isAvailable(): Boolean = unavailableReason == null

  private fun Symbols.hasTracingRuntime(): Boolean {
    if (metroTraceContext == null || metroTraceContextTrace == null) {
      return false
    }

    if (metroTraceContextInstant == null || metroTraceContextChild == null) {
      return false
    }

    return tracedMembersInjector != null && tracedProvider != null
  }
}
