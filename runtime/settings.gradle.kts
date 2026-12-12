// Copyright (C) 2024 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
pluginManagement {
  includeBuild("../build-logic")
  apply(from = "../gradle/repositories.gradle.kts")
  @Suppress("UNCHECKED_CAST")
  val metroSettingsRepositories = extra["metroSettingsRepositories"] as Action<Settings>
  metroSettingsRepositories.execute(settings)
}

plugins { id("com.fueledbycaffeine.google-maven-exclusive") }

dependencyResolutionManagement {
  versionCatalogs {
    create("libs") {
      from(files("../gradle/libs.versions.toml"))
      version("metroArtifacts", providers.gradleProperty("VERSION_NAME").get())
      version("kotlin", "2.3.0")
    }
  }
}

rootProject.name = "runtime"

// Resolve Metro catalog dependencies to projects in this build when running it standalone.
includeBuild(".")

include(
  ":interop-dagger",
  ":interop-guice",
  ":interop-jakarta",
  ":interop-javax",
  ":metro-trace",
  ":metrox-android",
  ":metrox-viewmodel",
  ":metrox-viewmodel-compose",
  ":runtime",
  ":runtime-coroutines",
)

enableFeaturePreview("NO_IMPLICIT_LOOKUP_IN_PARENT_PROJECTS")
