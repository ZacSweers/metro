// Copyright (C) 2025 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.benchmark.startup.android

import android.app.Activity
import android.os.Bundle
import android.os.Debug
import android.util.Log
import android.widget.Button
import android.widget.TextView
import androidx.tracing.trace
import dev.zacsweers.metro.benchmark.app.component.AppComponent

/** Show the first result before resolving the same graph on navigation. */
class MainActivity : Activity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    val app = application as BenchmarkApplication
    val open = Button(this)
    open.isAllCaps = false
    open.text = getString(R.string.open_contributions, app.initialCount)

    // The platform retains the graph for the next screen so R8 must preserve its creation.
    open.tag = app.appGraph
    open.setOnClickListener { view ->
      val graph = view.tag as AppComponent
      val count = trace("graphNavigation") { contributionCount(graph) }

      // Finish the optional trace before the benchmark can see the details screen.
      app.runtimeTracing?.flush()
      val details = TextView(this)
      details.text = getString(R.string.contributions, count)
      setContentView(details)
    }

    setContentView(open)
    // Signal that the app is fully drawn for startup benchmarking.
    reportFullyDrawn()

    // Collect process totals on a separate diagnostic launch.
    if (intent.getBooleanExtra("reportRuntimeStats", false)) {
      for (stat in listOf("art.gc.bytes-allocated", "art.gc.gc-count", "art.gc.gc-time")) {
        Log.i("MetroStartup", "$stat=${Debug.getRuntimeStat(stat) ?: "unavailable"}")
      }
    }
  }
}
