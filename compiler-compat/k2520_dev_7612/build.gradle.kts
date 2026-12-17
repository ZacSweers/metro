// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
plugins {
  alias(libs.plugins.kotlin.jvm)
  id("metro.publish")
}

metroArtifact {
  artifactId.set("compiler-compat-k2520_dev_7612")
  name.set("Metro Compiler Compat (Kotlin 2.5.20-dev-7612)")
}

dependencies {
  val kotlinVersion =
    providers.fileContents(layout.projectDirectory.file("version.txt")).asText.map { it.trim() }
  compileOnly(kotlinVersion.map { "org.jetbrains.kotlin:kotlin-compiler:$it" })
  compileOnly(libs.kotlin.stdlib)
  api(project(":compiler-compat"))
  implementation(project(":compiler-compat:k230"))
  implementation(project(":compiler-compat:k2320"))
  implementation(project(":compiler-compat:k250_dev_7307"))
  implementation(project(":compiler-compat:k250"))
}
