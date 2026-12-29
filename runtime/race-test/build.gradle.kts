// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0

// Unpublished test helper. It provides the raceTest DSL that runtime and runtime-coroutines use
// from commonTest, because KMP modules can't share test source sets.
plugins {
  alias(libs.plugins.kotlin.multiplatform)
  id("metro.base")
}

metroProject {
  configureCommonKmpTargets("metro-race-test")
  configureLincheckTests()
}

kotlin {
  sourceSets {
    commonMain { dependencies { implementation(libs.coroutines) } }
    // Modules that use the DSL also write JVM-only Lincheck suites against this API.
    jvmMain { dependencies { api(libs.lincheck) } }
    commonTest { dependencies { implementation(libs.kotlin.test) } }

    // The shared hierarchy puts native targets in nonWeb without going through nativeMain. This
    // edge lets the native actual reuse the stress runner that JVM also uses.
    nativeMain { dependsOn(getByName("nonWebMain")) }
  }

  compilerOptions { optIn.add("kotlin.concurrent.atomics.ExperimentalAtomicApi") }
}
