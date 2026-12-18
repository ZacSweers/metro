import org.jetbrains.kotlin.tooling.core.KotlinToolingVersion

// Copyright (C) 2025 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
plugins {
  id("devkit.compiler.library")
  id("metro.publish")
}

pluginDevKit {
  versionHierarchy {
    split("2.5.20-dev-6103")
    split("2.5.0-dev-7307")
    split("2.5.0-dev-6460")
    split("2.4.20")
    split("2.4.20-dev-6138")
    split("2.4.0")
    split("2.4.0-dev-2124")
    groupVersions("irAnnoContainerWithIrConstructorCall") {
      it in KotlinToolingVersion("2.3.20")..<KotlinToolingVersion("2.4.0-dev-2124")
    }
    split("2.3.20")
  }
}

metroArtifact {
  artifactId.set("compiler-compat")
  name.set("Metro Compiler Compat")
}

kotlin {
  sourceSets {
    commonTest {
      dependencies {
        implementation(libs.truth)
      }
    }
  }
}
