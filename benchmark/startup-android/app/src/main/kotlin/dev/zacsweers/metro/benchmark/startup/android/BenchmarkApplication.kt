// Copyright (C) 2025 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.benchmark.startup.android

import android.app.Application
import androidx.tracing.AbstractTraceDriver
import androidx.tracing.trace
import dev.zacsweers.metro.benchmark.app.component.AppComponent
import dev.zacsweers.metro.benchmark.app.component.createStartupGraph
import dev.zacsweers.metro.benchmark.app.component.resolveStartupInitializers
import dev.zacsweers.metro.benchmark.app.component.resolveStartupPlugins

/** Retains one graph across the launch and details screens. */
class BenchmarkApplication : Application(), AbstractTraceDriver.Factory {
  private val runtimeTracing by lazy { BenchmarkRuntimeTracing(this) }

  lateinit var appGraph: AppComponent
    private set

  var initialCount = 0
    private set

  override fun onCreate() {
    super.onCreate()
    val tracer =
      if (BuildConfig.METRO_RUNTIME_TRACING) {
        create().tracer
      } else {
        null
      }
    appGraph = trace("graphCreation") { createStartupGraph(tracer) }
    initialCount = trace("graphFirstResolution") { contributionCount(appGraph) }
  }

  override fun create(): AbstractTraceDriver {
    return runtimeTracing.createTraceDriver()
  }
}

/** Use both resolved sizes so R8 can see that the screen needs both sets. */
fun contributionCount(graph: AppComponent): Int {
  return resolveStartupPlugins(graph).size + resolveStartupInitializers(graph).size
}
