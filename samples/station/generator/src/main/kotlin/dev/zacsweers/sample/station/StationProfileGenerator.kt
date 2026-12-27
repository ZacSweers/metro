// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.sample.station

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.uiAutomator
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class StationProfileGenerator {
  @get:Rule val profile = BaselineProfileRule()

  @Test
  fun browseStations() =
    profile.collect(packageName = "dev.zacsweers.sample.station") {
      startActivityAndWait()
      uiAutomator {
        onElement(timeoutMs = 30_000) { text?.toString() == "Grand Central" }.click()
        onElement { text?.toString() == "4, 5, 6, 7, S" }
        onElement { text?.toString() == "All stations" }.click()
        onElement { text?.toString() == "Union Square" }
      }
    }
}
