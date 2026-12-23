// Copyright (C) 2025 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.benchmark.startup.android

import android.os.Build
import android.util.Log
import androidx.benchmark.macro.ArtMetric
import androidx.benchmark.macro.BaselineProfileMode
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.ExperimentalMetricApi
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.StartupTimingMetric
import androidx.benchmark.macro.TraceSectionMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Runs the same cold launch and details screen on one minified APK. A cold process can still use
 * precompiled code. Run with ./gradlew :startup-android:benchmark:connectedBenchmarkAndroidTest.
 */
@RunWith(AndroidJUnit4::class)
@OptIn(ExperimentalMetricApi::class)
class StartupBenchmarks {

  @get:Rule val benchmarkRule = MacrobenchmarkRule()

  private val device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
  private val arguments = InstrumentationRegistry.getArguments()

  @Test fun startupNone() = measureStartup(CompilationMode.None())

  @Test
  fun startupPartial() =
    measureStartup(CompilationMode.Partial(baselineProfileMode = BaselineProfileMode.Require))

  @Test fun startupFull() = measureStartup(CompilationMode.Full())

  /** The app reads both sets before its first frame and again when the user opens details. */
  private fun measureStartup(mode: CompilationMode) {
    benchmarkRule.measureRepeated(
      packageName = PACKAGE_NAME,
      metrics =
        listOf(
          StartupTimingMetric(),
          TraceSectionMetric("graphCreation", TraceSectionMetric.Mode.First),
          TraceSectionMetric("graphFirstResolution", TraceSectionMetric.Mode.First),
          TraceSectionMetric("graphNavigation", TraceSectionMetric.Mode.First),
          ArtMetric(),
        ),
      compilationMode = mode,
      iterations = 10,
      startupMode = StartupMode.COLD,
      setupBlock = {
        if (iteration == 0) {
          prepareAndRecordCompilation(mode)
        }

        pressHome()
      },
    ) {
      startActivityAndWait()
      val open = checkNotNull(device.wait(Until.findObject(By.textStartsWith("Open ")), 5_000))
      val expected = open.text.removePrefix("Open ")
      open.click()
      check(device.wait(Until.hasObject(By.text(expected)), 5_000))
    }
  }

  /** Finish profile compilation and record ART state before the first measured process starts. */
  private fun prepareAndRecordCompilation(mode: CompilationMode) {
    val command =
      if (Build.VERSION.SDK_INT >= 34) {
        "pm art dump $PACKAGE_NAME"
      } else {
        "dumpsys package $PACKAGE_NAME"
      }

    fun readStatus() = device.executeShellCommand(command).lines().filter { "[status=" in it }

    fun List<String>.primary() = firstOrNull { "[primary-abi]" in it } ?: firstOrNull()

    // ART can skip merging a small current profile even when dexopt itself is forced.
    val initial = readStatus()
    val needsProfile =
      mode is CompilationMode.Partial && "[status=verify]" in initial.primary().orEmpty()
    val forceMerge = needsProfile && canForceProfileMerge()
    val rows =
      if (forceMerge) {
        device.executeShellCommand(
          "pm compile -f -m speed-profile --force-merge-profile $PACKAGE_NAME",
        )
        readStatus()
      } else {
        initial
      }

    val retry =
      if (forceMerge) {
        "Retried verify with --force-merge-profile\n"
      } else {
        ""
      }
    val result = retry + rows.joinToString("\n").ifEmpty { "unavailable" }
    Log.i("MetroStartup", "$mode: $result")
    arguments.getString("additionalTestOutputDir")?.let { directory ->
      File(directory, "art-$mode.txt").writeText(result)
    }

    // A successful profile install can still leave ART in verify mode.
    val status = rows.primary()
    if (status == null) {
      check(!forceMerge) { "ART status unavailable after forcing the profile merge" }
      return
    }

    val filter = status.substringAfter("[status=").substringBefore(']')
    val matches =
      when (mode) {
        is CompilationMode.Partial -> filter == "speed-profile"
        is CompilationMode.Full -> filter == "speed"
        is CompilationMode.None -> filter in setOf("verify", "quicken", "run-from-apk")
        else -> error("Unexpected compilation mode $mode")
      }

    check(matches) { "Requested $mode but ART reported $status" }
  }

  /** Respect externally prepared compilation states and dry runs on every ART version. */
  private fun canForceProfileMerge(): Boolean {
    val dryRun = arguments.getString("androidx.benchmark.dryRunMode.enable").toBoolean()
    val compile = arguments.getString("androidx.benchmark.compilation.enabled", "true").toBoolean()
    if (dryRun || !compile) {
      return false
    }

    return "--force-merge-profile" in device.executeShellCommand("pm help")
  }

  companion object {
    private const val PACKAGE_NAME = "dev.zacsweers.metro.benchmark.startup.android"
  }
}
