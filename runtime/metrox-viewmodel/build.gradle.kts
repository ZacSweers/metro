// Copyright (C) 2025 Zac Sweers
// SPDX-License-Identifier: Apache-2.0

plugins {
  alias(libs.plugins.kotlin.multiplatform)
  id("metro.base")
  id("metro.publish")
  id("metro.baselineProfiles")
}

metroArtifact {
  artifactId.set("metrox-viewmodel")
  name.set("Metrox ViewModel")
}

metroProject { configureCommonKmpTargets("metrox-viewmodel", requiresAndroidXDeps = true) }

kotlin {
  android { namespace = "dev.zacsweers.metrox.viewmodel" }

  sourceSets {
    commonMain {
      dependencies {
        api(libs.metro.runtime)
        api(libs.jetbrains.lifecycle.viewmodel)
      }
    }
    commonTest { dependencies { implementation(libs.kotlin.test) } }
  }
}

// Lifecycle 2.11.0 pulls in stdlib 2.3.20, which the Kotlin 2.3.0 web linkers can't use.
configurations.named("jsTestRuntimeClasspath") {
  resolutionStrategy.force("org.jetbrains.kotlin:kotlin-stdlib-js:${libs.versions.kotlin.get()}")
}

configurations.named("wasmJsTestRuntimeClasspath") {
  resolutionStrategy.force(
    "org.jetbrains.kotlin:kotlin-stdlib-wasm-js:${libs.versions.kotlin.get()}",
  )
}
