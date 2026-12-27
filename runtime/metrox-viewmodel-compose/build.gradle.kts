// Copyright (C) 2025 Zac Sweers
// SPDX-License-Identifier: Apache-2.0

plugins {
  alias(libs.plugins.kotlin.multiplatform)
  alias(libs.plugins.kotlin.plugin.compose)
  alias(libs.plugins.compose)
  id("metro.base")
  id("metro.publish")
  id("metro.baselineProfiles")
}

metroArtifact {
  artifactId.set("metrox-viewmodel-compose")
  name.set("Metrox ViewModel Compose")
}

metroProject { configureCommonKmpTargets("metrox-viewmodel-compose", isComposeTarget = true) }

kotlin {
  android { namespace = "dev.zacsweers.metrox.viewmodel.compose" }

  sourceSets {
    commonMain {
      dependencies {
        api(libs.metro.viewmodel)
        api(libs.jetbrains.lifecycle.viewmodel.compose)
      }
    }
    jvmTest {
      dependencies {
        implementation(libs.junit)
        implementation(libs.truth)
        implementation(compose.desktop.currentOs)
        implementation(libs.compose.ui.test)
        implementation(libs.compose.ui.test.junit4)
      }
    }
  }
}
