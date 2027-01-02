// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.racetest

/** Native has no model checker, so racers run on real threads. */
actual fun raceTest(stressIterations: Int, scenario: RaceScope.() -> Unit) {
  stressRaceTest(stressIterations, scenario = scenario)
}
