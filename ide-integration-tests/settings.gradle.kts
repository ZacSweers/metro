// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
pluginManagement {
  includeBuild("../build-logic")
  extra["metro.repositories.ideStarter"] = true
  apply(from = "../gradle/repositories.gradle.kts")
  @Suppress("UNCHECKED_CAST")
  val metroSettingsRepositories = extra["metroSettingsRepositories"] as Action<Settings>
  metroSettingsRepositories.execute(settings)
}

dependencyResolutionManagement {
  versionCatalogs { maybeCreate("libs").apply { from(files("../gradle/libs.versions.toml")) } }
}

plugins {
  id("com.gradle.develocity") version "4.6.1"
  id("com.fueledbycaffeine.google-maven-exclusive")
}

rootProject.name = "metro-ide-integration-tests"

// Skip the Metro included build when artifacts are pre-built (e.g., CI matrix jobs).
// This avoids configuring the full Metro project (and downloading Konan, etc.).
if (System.getenv("METRO_PREBUILT") == null) {
  includeBuild("..") { name = "metro" }
}

develocity {
  buildScan {
    termsOfUseUrl = "https://gradle.com/terms-of-service"
    termsOfUseAgree = "yes"

    tag(if (System.getenv("CI").isNullOrBlank()) "Local" else "CI")

    obfuscation {
      username { "Redacted" }
      hostname { "Redacted" }
      ipAddresses { addresses -> addresses.map { "0.0.0.0" } }
    }
  }
}

enableFeaturePreview("NO_IMPLICIT_LOOKUP_IN_PARENT_PROJECTS")
