// Copyright (C) 2025 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
plugins {
  kotlin("jvm") version "2.2.20" // sigh, gradle
  `kotlin-dsl`
}

kotlin {
  jvmToolchain(libs.versions.jdk.get().toInt())
  // https://github.com/gradle/gradle/issues/40332
  compilerOptions {
    freeCompilerArgs.addAll(
      "-Xwarning-level=DEPRECATION_ERROR:disabled",
      "-Xwarning-level=ERROR_SEVERITY_CHANGED:disabled",
    )
  }
}

dependencies {
  compileOnly(libs.kotlin.gradlePlugin)
  compileOnly(libs.android.gradlePlugin)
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
  implementation(
    libs.plugins.devkit.compiler.plugin.get().run { "$pluginId:$pluginId.gradle.plugin:$version" },
  )
  implementation(
    libs.plugins.devkit.functional.test.publishing.get().run {
      "$pluginId:$pluginId.gradle.plugin:$version"
    },
  )
}
