// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.benchmark.startup.android

import android.content.Context
import androidx.tracing.wire.TraceDriver
import androidx.tracing.wire.TraceSink
import androidx.tracing.wire.createPerfettoFile

/**
 * Macrobenchmark can start and stop the app during setup. Only a launch that reaches the details
 * screen exports a trace to the app's external media directory.
 */
class BenchmarkRuntimeTracing(context: Context) {
  private val pendingTrace =
    checkNotNull(context.externalMediaDirs.firstOrNull()?.resolve("metro-runtime-trace.pending")) {
      "Metro runtime tracing requires external storage"
    }
  private val driver: TraceDriver

  init {
    // TraceSink appends to any bytes left by a previous setup process.
    check(!pendingTrace.exists() || pendingTrace.delete()) {
      "Failed to clear the pending Metro trace"
    }

    val sink = TraceSink(context = context, fileProvider = { pendingTrace })
    driver = TraceDriver(context, sink, isCategoryEnabled = { true })
  }

  val tracer
    get() = driver.tracer

  /** Move the completed trace into the directory that the benchmark script pulls. */
  fun flush() {
    driver.flush()
    val directory = pendingTrace.resolveSibling("metro-runtime-traces").apply { mkdirs() }
    check(pendingTrace.renameTo(directory.createPerfettoFile())) {
      "Failed to export Metro runtime trace"
    }
  }
}
