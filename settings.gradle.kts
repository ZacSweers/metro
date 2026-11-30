// Copyright (C) 2024 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
pluginManagement {
  includeBuild("build-logic")
  providers.gradleProperty("kotlin_repo_url").orNull?.let {
    extra["metro.repositories.firstMavenRepository"] = uri(it)
  }
  apply(from = "gradle/repositories.gradle.kts")
  @Suppress("UNCHECKED_CAST")
  val metroSettingsRepositories = extra["metroSettingsRepositories"] as Action<Settings>
  metroSettingsRepositories.execute(settings)
  plugins { id("com.gradle.develocity") version "4.6.1" }
}

plugins { id("com.gradle.develocity") }

rootProject.name = "metro"

include(
  ":compiler",
  ":compiler-compat",
  ":compiler-tests",
  ":gradle-plugin",
  ":graphs",
  ":graph-viewer",
  ":interop-dagger",
  ":interop-javax",
  ":interop-jakarta",
  ":interop-guice",
  ":metro-trace",
  ":metro-common",
  ":metrox-android",
  ":metrox-viewmodel",
  ":metrox-viewmodel-compose",
  ":runtime",
  ":runtime-coroutines",
)

val VERSION_NAME: String by extra.properties

develocity {
  buildScan {
    termsOfUseUrl = "https://gradle.com/terms-of-service"
    termsOfUseAgree = "yes"

    tag(if (System.getenv("CI").isNullOrBlank()) "Local" else "CI")
    tag(VERSION_NAME)

    obfuscation {
      username { "Redacted" }
      hostname { "Redacted" }
      ipAddresses { addresses -> addresses.map { "0.0.0.0" } }
    }
  }
}

enableFeaturePreview("NO_IMPLICIT_LOOKUP_IN_PARENT_PROJECTS")
