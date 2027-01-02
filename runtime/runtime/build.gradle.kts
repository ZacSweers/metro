// Copyright (C) 2024 Zac Sweers
// SPDX-License-Identifier: Apache-2.0

plugins {
  alias(libs.plugins.kotlin.multiplatform)
  id("metro.base")
  id("metro.publish")
  id("metro.baselineProfiles")
}

metroArtifact {
  artifactId.set("runtime")
  name.set("Metro Runtime")
}

metroProject {
  configureCommonKmpTargets("metro-runtime")
  configureLincheckTests()
}

kotlin {
  android {
    namespace = "dev.zacsweers.metro"

    optimization {
      consumerKeepRules.apply {
        publish = true
        file("src/jvmMain/resources/META-INF/proguard/metro-runtime.pro")
      }
    }
  }

  sourceSets {
    commonTest {
      dependencies {
        implementation(libs.kotlin.test)
        implementation(libs.coroutines)
        implementation(libs.coroutines.test)
        implementation(project(":race-test"))
      }
    }
  }

  compilerOptions {
    freeCompilerArgs.add("-Xexpect-actual-classes")
    optIn.add("kotlin.js.ExperimentalJsStatic")
  }
}
