// Copyright (C) 2025 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
// The Android test plugin keeps every class and member, even with minification enabled.
// Use a self-instrumenting application so R8 can optimize the generated graph.
plugins { alias(libs.plugins.android.application) }

val runtimeTracingEnabled =
  providers.gradleProperty("metro.benchmark.runtimeTracing").map(String::toBoolean).getOrElse(false)

android {
  namespace = "dev.zacsweers.metro.benchmark.startup.android.microbenchmark"
  compileSdk = 37

  defaultConfig {
    minSdk = 28
    targetSdk = 36
    buildConfigField("boolean", "METRO_RUNTIME_TRACING", runtimeTracingEnabled.toString())
  }

  buildTypes {
    release {
      isDebuggable = false
      isMinifyEnabled = true
      isShrinkResources = true
      signingConfig = signingConfigs.getByName("debug")
      proguardFiles(
        getDefaultProguardFile("proguard-android-optimize.txt"),
        "../app/proguard-rules.pro",
        "benchmark.pro",
      )
    }

    create("benchmark") {
      isDebuggable = false
      signingConfig = signingConfigs.getByName("debug")
      matchingFallbacks += listOf("release")
    }
  }

  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
  }

  buildFeatures { buildConfig = true }
}

dependencies {
  implementation(libs.androidx.benchmark.micro)
  implementation(libs.androidx.test.runner)
  implementation(libs.androidx.test.ext.junit)
  implementation(libs.androidx.tracing.wire)

  // Depend on the generated app component
  implementation(project(":app:component"))
}

androidComponents { beforeVariants(selector().withBuildType("debug")) { it.enable = false } }
