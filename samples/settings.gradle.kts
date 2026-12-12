// Copyright (C) 2025 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
pluginManagement {
  includeBuild("../build-logic")
  providers.gradleProperty("kotlin_repo_url").orNull?.let {
    extra["metro.repositories.firstMavenRepository"] = uri(it)
  }
  extra["metro.repositories.mavenLocal"] = true
  extra["metro.repositories.pluginMavenCentral"] = false
  apply(from = "../gradle/repositories.gradle.kts")
  @Suppress("UNCHECKED_CAST")
  val metroSettingsRepositories = extra["metroSettingsRepositories"] as Action<Settings>
  metroSettingsRepositories.execute(settings)
  plugins {
    id("com.gradle.develocity") version "4.6.1"
    id("com.android.settings") version "9.1.1"
  }
}

dependencyResolutionManagement {
  val kotlinVersion = providers.gradleProperty("kotlin_version").orNull
  versionCatalogs {
    maybeCreate("libs").apply {
      from(files("../gradle/libs.versions.toml"))
      if (kotlinVersion != null) {
        version("kotlin", kotlinVersion)
      }
    }
  }
}

plugins {
  id("com.fueledbycaffeine.google-maven-exclusive")
  id("com.gradle.develocity")
  id("com.android.settings")
}

android {
  compileSdk = 37
  targetSdk = 36
  minSdk = 28
}

rootProject.name = "metro-samples"

include(
  ":android-app",
  ":circuit-app",
  ":compose-viewmodels:androidApp",
  ":compose-viewmodels:app",
  ":compose-viewmodels:desktopApp",
  ":compose-viewmodels:screen-details",
  ":compose-viewmodels:screen-home",
  ":compose-viewmodels:screen-settings",
  ":graph-analysis",
  ":integration-tests",
  ":interop:customAnnotations-dagger",
  ":interop:customAnnotations-guice",
  ":interop:customAnnotations-hilt",
  ":interop:customAnnotations-hilt:lib",
  ":interop:customAnnotations-kotlinInject",
  ":interop:dependencies-dagger",
  ":interop:dependencies-kotlinInject",
  ":weather-app",
)

// Kotlin/JS resolves npm projects through direct Gradle build participants.
includeBuild("../runtime")

includeBuild("..")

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
