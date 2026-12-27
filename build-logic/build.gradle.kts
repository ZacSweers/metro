// Copyright (C) 2025 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
plugins {
  kotlin("jvm") version "2.2.20" // sigh, gradle
  `kotlin-dsl`
}

kotlin { jvmToolchain(libs.versions.jdk.get().toInt()) }

dependencies {
  compileOnly(libs.kotlin.gradlePlugin)
  compileOnly(libs.android.gradlePlugin)
  compileOnly(
    libs.plugins.baselineProfile.get().run { "$pluginId:$pluginId.gradle.plugin:$version" },
  )
  implementation(
    libs.plugins.mavenPublish.get().run { "$pluginId:$pluginId.gradle.plugin:$version" },
  )
  implementation(
    libs.plugins.dependencyGuard.get().run { "$pluginId:$pluginId.gradle.plugin:$version" },
  )
  implementation(libs.plugins.metalava.get().run { "$pluginId:$pluginId.gradle.plugin:$version" })
  implementation(libs.plugins.dokka.get().run { "$pluginId:$pluginId.gradle.plugin:$version" })
  // Force the latest R8 to match what we use the minified JMH tests
  implementation(libs.r8)
  implementation(libs.foundry.betterProps)
}
