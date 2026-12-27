// Copyright (C) 2024 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
import kotlinx.validation.ExperimentalBCVApi
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension

buildscript {
  configurations.classpath {
    // TestKit brings a newer Kotlin BOM. KGP calls the daemon client from its own release.
    resolutionStrategy.force(
      "org.jetbrains.kotlin:kotlin-daemon-client:${libs.versions.kotlin.get()}",
    )
  }
}

plugins {
  alias(libs.plugins.kotlin.multiplatform) apply false
  alias(libs.plugins.kotlin.jvm) apply false
  alias(libs.plugins.android.kmp) apply false
  alias(libs.plugins.android.library) apply false
  alias(libs.plugins.baselineProfile) apply false
  alias(libs.plugins.mavenPublish) apply false
  alias(libs.plugins.dokka) apply false
  alias(libs.plugins.testkit) apply false
  alias(libs.plugins.binaryCompatibilityValidator)
  id("metro.yarnNode")
}

apiValidation {
  ignoredPackages += metroApiIgnoredPackages
  nonPublicMarkers += metroApiNonPublicMarkers
  @OptIn(ExperimentalBCVApi::class) klib { enabled = true }
}

tasks.register("installForFunctionalTest")

// Root lifecycle commands include all runtime projects in the same task graph.
for (taskName in listOf("check", "publish", "publishToMavenLocal")) {
  tasks.register("${taskName}Libraries") {
    dependsOn(subprojects.map { "${it.path}:$taskName" })
  }
}

// These targets are available in the runtime build's Kotlin 2.3 Gradle plugin.
configure(listOf(project(":runtime"), project(":runtime-coroutines"))) {
  plugins.withId("org.jetbrains.kotlin.multiplatform") {
    extensions.configure<KotlinMultiplatformExtension> {
      @Suppress("DEPRECATION") macosX64()
      @Suppress("DEPRECATION") tvosX64()
      @Suppress("DEPRECATION") watchosX64()
    }
  }
}

subprojects {
  apply(plugin = "metro.base")

  plugins.withId("maven-publish") {
    extensions.configure<PublishingExtension> {
      repositories
        .withType<MavenArtifactRepository>()
        .matching { it.name.equals("FunctionalTest", ignoreCase = true) }
        .configureEach {
          url =
            rootProject.layout.projectDirectory.dir("../build/functionalTestRepo").asFile.toURI()
        }
    }
  }
  group = project.property("GROUP") as String
  version = project.property("VERSION_NAME") as String
}
