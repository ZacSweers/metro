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

plugins {
  id("com.gradle.develocity")
  id("com.fueledbycaffeine.google-maven-exclusive")
}

rootProject.name = "metro"

dependencyResolutionManagement.versionCatalogs {
  maybeCreate("libs").apply {
    version("metroArtifacts", providers.gradleProperty("VERSION_NAME").get())
  }
}

includeBuild("runtime")

include(
  ":compiler",
  ":compiler-compat",
  ":compiler-compat:latest",
  ":compiler-tests",
  ":gradle-plugin",
  ":graphs",
  ":graph-viewer",
  ":metro-common",
)

// Include compiler-compat versions
rootProject.projectDir.resolve("compiler-compat").listFiles()!!.forEach {
  if (it.isDirectory && it.name.startsWith("k") && File(it, "version.txt").exists()) {
    include(":compiler-compat:${it.name}")
  }
}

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
