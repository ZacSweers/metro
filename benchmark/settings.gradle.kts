// Copyright (C) 2025 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
pluginManagement {
  includeBuild("../build-logic") { name = "benchmark-build-logic" }
  extra["metro.repositories.mavenLocal"] = true // For local testing
  apply(from = "../gradle/repositories.gradle.kts")
  val metroSettingsRepositories: Action<Settings> by extra
  metroSettingsRepositories.execute(settings)
  plugins { id("com.gradle.develocity") version "4.6.2" }
}

dependencyResolutionManagement {
  versionCatalogs {
    maybeCreate("libs").apply {
      from(files("../gradle/libs.versions.toml"))
      providers.gradleProperty("benchmarkKotlinVersion").orNull?.let { version("kotlin", it) }

      // Override Metro version if METRO_VERSION is set
      val metroVersion = System.getenv("METRO_VERSION")
      if (!metroVersion.isNullOrEmpty()) {
        version("metro", metroVersion)
        version("metroArtifacts", metroVersion)
      }
    }
  }
}

plugins { id("com.gradle.develocity") }

rootProject.name = "metro-benchmark"

val metroVersion = System.getenv("METRO_VERSION")

if (metroVersion.isNullOrEmpty()) {
  // Keep the benchmark conventions and dependency catalog in this checkout.
  val metroRoot =
    file(providers.environmentVariable("METRO_LOCAL_CLONE").getOrElse("..")).canonicalFile
  val runtimeRoot = metroRoot.resolve("runtime")

  // Older revisions include :runtime in the main build.
  if (runtimeRoot.resolve("settings.gradle.kts").isFile) {
    includeBuild(runtimeRoot)
  }

  includeBuild(metroRoot)
}

val generatedProjects = file("generated-projects.txt")

if (generatedProjects.exists()) {
  var isMultiplatform = false
  for (line in generatedProjects.readLines()) {
    // Skip blank lines and comments
    if (line.startsWith('#')) {
      if (line.startsWith("# multiplatform: ")) {
        isMultiplatform = line.removePrefix("# multiplatform: ").toBoolean()
      }
      continue
    }
    if (line.isBlank()) continue
    include(line)
  }
  // Static startup benchmark modules
  include(":startup-jvm")
  include(":startup-jvm:minified-jar")
  include(":startup-jvm-minified")
  include(":startup-android:app")
  include(":startup-android:benchmark")
  include(":startup-android:microbenchmark")
  if (isMultiplatform) {
    include(":startup-multiplatform")
  }
}

develocity {
  buildScan {
    termsOfUseUrl = "https://gradle.com/terms-of-service"
    termsOfUseAgree = "yes"
    publishing.onlyIf { false }

    tag(if (System.getenv("CI").isNullOrBlank()) "Local" else "CI")

    obfuscation {
      username { "Redacted" }
      hostname { "Redacted" }
      ipAddresses { addresses -> addresses.map { "0.0.0.0" } }
    }
  }
}

enableFeaturePreview("NO_IMPLICIT_LOOKUP_IN_PARENT_PROJECTS")
