// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.racetest

/**
 * Model-checks [scenario] when `jvmLincheckTest` runs the test and stress-tests it otherwise.
 *
 * The stress path never touches Lincheck, so `jvmTest` works on JDKs that Lincheck rejects.
 */
actual fun raceTest(stressIterations: Int, scenario: RaceScope.() -> Unit) {
  if (isLincheckRun) {
    lincheckRaceTest(scenario = scenario)
  } else {
    stressRaceTest(stressIterations, scenario = scenario)
  }
}

/** The `jvmLincheckTest` task sets this property. */
private val isLincheckRun: Boolean
  get() = java.lang.Boolean.getBoolean("metro.raceTest.lincheck")
