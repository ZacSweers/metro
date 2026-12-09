// Copyright (C) 2025 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
plugins {
  alias(libs.plugins.kotlin.jvm)
  id("metro.publish")
}

metroArtifact {
  artifactId.set("interop-dagger")
  name.set("Metro Dagger Inteorp")
}

dependencies {
  api(libs.metro.runtime)
  api(libs.metro.interop.javax)
  api(libs.metro.interop.jakarta)
  api(libs.dagger.runtime)
}
