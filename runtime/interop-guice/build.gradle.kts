// Copyright (C) 2025 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
plugins {
  alias(libs.plugins.kotlin.jvm)
  id("metro.publish")
}

metroArtifact {
  artifactId.set("interop-guice")
  name.set("Metro Guice Interop")
}

dependencies {
  api(libs.metro.runtime)
  // Guice dropped javax.inject in 7.0
  api(libs.metro.interop.jakarta)
  api(libs.guice)
}
