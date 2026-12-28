// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
@file:OptIn(dev.zacsweers.metro.gradle.ExperimentalMetroGradleApi::class)

plugins {
  alias(libs.plugins.kotlin.jvm)
  id("dev.zacsweers.metro")
}

metro { interop { hilt {} } }

dependencies {
  implementation(libs.hilt.core)
  implementation(project(":interop:customAnnotations-hilt:lib"))
  testImplementation(libs.kotlin.test)
}
