// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0

plugins {
  alias(libs.plugins.kotlin.multiplatform)
  id("metro.base")
  id("metro.publish")
  id("metro.baselineProfiles")
}

metroArtifact {
  artifactId.set("runtime-coroutines")
  name.set("Metro Runtime (Coroutines)")
}

metroProject {
  configureCommonKmpTargets("metro-runtime-coroutines")
  configureLincheckTests()
}

kotlin {
  android { namespace = "dev.zacsweers.metro.coroutines" }

  sourceSets {
    commonMain {
      dependencies {
        api(libs.metro.runtime)
        implementation(libs.coroutines)
      }
    }
    commonTest {
      dependencies {
        implementation(libs.kotlin.test)
        implementation(libs.coroutines.test)
        implementation(project(":race-test"))
      }
    }
  }

  compilerOptions { freeCompilerArgs.add("-Xexpect-actual-classes") }
}

// jvmLincheckTest sets its own fork count. Its forks get a larger heap than these tests need.
tasks
  .withType<Test>()
  .named { it != "jvmLincheckTest" }
  .configureEach { maxParallelForks = Runtime.getRuntime().availableProcessors() * 2 }
