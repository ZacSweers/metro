// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
@file:OptIn(ExperimentalMetroGradleApi::class)

import dev.zacsweers.metro.gradle.ExperimentalMetroGradleApi

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.plugin.compose)
  id("androidx.baselineprofile.apptarget")
  id("dev.zacsweers.metro")
}

android {
  namespace = "dev.zacsweers.sample.station"
  buildFeatures { compose = true }
}

metro {
  enableSuspendProviders.set(true)
  interop {
    includeDagger()
    includeGuice()
  }
}

dependencies {
  implementation(libs.metro.android)
  implementation(libs.metro.viewmodel)
  implementation(libs.metro.viewmodelCompose)
  implementation(libs.androidx.activity)
  implementation(libs.androidx.profileinstaller)
  implementation(libs.compose.material3)
  implementation(libs.coroutines)
}
