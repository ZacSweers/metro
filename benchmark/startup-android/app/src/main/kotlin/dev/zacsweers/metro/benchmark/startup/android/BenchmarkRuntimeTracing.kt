// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.benchmark.startup.android

import android.content.Context
import androidx.tracing.AbstractTraceDriver
import androidx.tracing.wire.TraceDriver
import androidx.tracing.wire.TraceSink
import androidx.tracing.wire.createPerfettoFile

/**
 * Owns the optional Android runtime trace driver for startup benchmarks.
 *
 * Traced builds write to the target app's external media directory; the macrobenchmark flushes the
 * AndroidX trace driver after each launch, and the benchmark script pulls the finalized trace
 * files.
 */
class BenchmarkRuntimeTracing(private val context: Context) {
  private val traceDirectory =
    if (!BuildConfig.METRO_RUNTIME_TRACING) {
      null
    } else {
      context.externalMediaDirs.firstOrNull()?.resolve("metro-runtime-traces")?.apply { mkdirs() }
    }

  private val traceDriver: TraceDriver? by lazy {
    val directory = traceDirectory
    if (directory == null) {
      null
    } else {
      val sink = TraceSink(context = context, fileProvider = { directory.createPerfettoFile() })
      TraceDriver(context, sink, isCategoryEnabled = { true })
    }
  }

  fun createTraceDriver(): AbstractTraceDriver {
    return traceDriver ?: TraceDriver.getStubTraceDriver()
  }
}
