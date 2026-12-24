// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0

import java.net.URI

val metroMavenCentralMirrorUrl = "https://maven-central.storage-download.googleapis.com/maven2/"
val metroGradlePluginPortalMirrorUrl =
  "https://cache-redirector.jetbrains.com/plugins.gradle.org/m2"

// Use the same groups on Central and its mirror across all builds. Keep IntelliJ Platform
// artifacts on JetBrains repositories so a rate limit on Central can't block them.
val metroMavenCentralContent =
  Action<RepositoryContentDescriptor> {
    includeGroupByRegex(
      "(aopalliance|jakarta|javax|junit|software|commons-(codec|io|logging))(\\..*)?",
    )
    includeGroupAndSubgroups("co.touchlab")
    includeGroup("com.google")
    includeGroupByRegex(
      "com\\.(almworks|autonomousapps|charleskorn|dropbox|fasterxml|github|googlecode|gradleup|ibm|jakewharton|palantir|slack|squareup|sun|vanniktech|willowtreeapps)(\\..*)?",
    )
    includeGroupByRegex(
      "com\\.google\\.(auto|code|crypto|dagger|devtools|errorprone|flatbuffers|googlejavaformat|guava|inject|j2objc|jimfs|protobuf|testparameterinjector|truth)(\\..*)?",
    )
    includeGroupAndSubgroups("dev.drewhamilton")
    includeGroupAndSubgroups("dev.zacsweers")
    includeGroupByRegex("io\\.(github|insert-koin|ktor|netty|outfoxx|smallrye|undertow)(\\..*)?")
    includeGroupAndSubgroups("it.krzeminski")
    includeGroupAndSubgroups("me.tatarka")
    includeGroupByRegex("net\\.(java|ltgt|sf|thauvin)(\\..*)?")
    includeGroupByRegex(
      "org\\.(apache|apiguardian|atteo|bitbucket|bouncycastle|checkerframework|codehaus|commonmark|conscrypt|eclipse|freemarker|glassfish|hamcrest|jboss|jdom|jetbrains|jsoup|jspecify|junit|jvnet|mockito|openjdk|opentest4j|ow2|robolectric|slf4j|sonatype|springframework|tensorflow|tukaani|vafer|wildfly|yaml)(\\..*)?",
    )

    // These JetBrains plugins publish their markers and implementations to the Plugin Portal.
    excludeModule(
      "org.jetbrains.intellij.platform",
      "org.jetbrains.intellij.platform.gradle.plugin",
    )
    excludeModule("org.jetbrains.intellij.platform", "intellij-platform-gradle-plugin")
    excludeModule(
      "org.jetbrains.kotlinx.benchmark",
      "org.jetbrains.kotlinx.benchmark.gradle.plugin",
    )
    excludeModule("org.jetbrains.kotlinx", "kotlinx-benchmark-plugin")
  }

val metroMavenCentralMirror =
  Action<RepositoryHandler> {
    // Prefer the mirror to avoid Maven Central rate limits and outages.
    maven(metroMavenCentralMirrorUrl).content(metroMavenCentralContent)
  }

val metroMavenCentralRepositories =
  Action<RepositoryHandler> {
    metroMavenCentralMirror.execute(this)
    mavenCentral().content(metroMavenCentralContent)
  }

val metroGoogleRepository =
  Action<RepositoryHandler> {
    exclusiveContent {
      forRepository { google() }
      filter {
        includeGroupAndSubgroups("androidx")
        includeGroupAndSubgroups("com.android")
        includeGroupAndSubgroups("com.google.android")
        includeGroup("com.google.testing.platform")
      }
    }
  }

extra["metroMavenCentralMirrorUrl"] = metroMavenCentralMirrorUrl

extra["metroGradlePluginPortalMirrorUrl"] = metroGradlePluginPortalMirrorUrl

extra["metroMavenCentralRepositories"] = metroMavenCentralRepositories

extra["metroGoogleRepository"] = metroGoogleRepository

extra["metroSettingsRepositories"] =
  Action<Settings> {
    val options = extra.properties

    fun repositoryOption(name: String, default: Boolean = false): Boolean =
      options["metro.repositories.$name"] as Boolean? ?: default

    val buildLogic = repositoryOption("buildLogic")
    val includeIdeStarter = repositoryOption("ideStarter")
    val includeMavenLocal = repositoryOption("mavenLocal")
    val includePluginMavenCentral = repositoryOption("pluginMavenCentral", default = true)
    val includeKotlinIntellijDependencies =
      repositoryOption("kotlinIntellijDependencies", default = true)
    val firstMavenRepository = options["metro.repositories.firstMavenRepository"] as URI?

    fun RepositoryContentDescriptor.includePlugin(id: String, module: String, group: String = id) {
      includeModule(id, "$id.gradle.plugin")
      includeModule(group, module)
    }

    val pluginPortalContent =
      Action<RepositoryContentDescriptor> {
        includePlugin("com.gradle.develocity", "develocity-gradle-plugin", group = "com.gradle")
        includePlugin("me.champeau.jmh", "jmh-gradle-plugin")
        includePlugin("me.tylerbwong.gradle.metalava", "plugin")
        includePlugin("org.gradle.test-retry", "test-retry-gradle-plugin", group = "org.gradle")
        includePlugin(
          "org.gradle.kotlin.kotlin-dsl",
          "gradle-kotlin-dsl-plugins",
          group = "org.gradle.kotlin",
        )
        includePlugin("org.jetbrains.intellij.platform", "intellij-platform-gradle-plugin")
        includePlugin(
          "org.jetbrains.kotlinx.benchmark",
          "kotlinx-benchmark-plugin",
          group = "org.jetbrains.kotlinx",
        )
      }

    fun RepositoryHandler.addMetroRepositories(forPlugins: Boolean) {
      val overrideRepository = firstMavenRepository?.let { maven(it) }
      metroMavenCentralMirror.execute(this)

      if (!forPlugins || !buildLogic) {
        metroGoogleRepository.execute(this)
      }

      val usePluginPortal = forPlugins || buildLogic
      if (usePluginPortal) {
        maven(metroGradlePluginPortalMirrorUrl).content(pluginPortalContent)
      }

      val localRepository = if (includeMavenLocal) mavenLocal() else null
      if (!buildLogic) {
        val kotlinRepositoryBase = "https://redirector.kotlinlang.org/maven"
        val kotlinBootstrap =
          maven("$kotlinRepositoryBase/bootstrap") {
            content { includeGroupAndSubgroups("org.jetbrains.kotlin") }
          }
        maven("$kotlinRepositoryBase/dev/") {
          content { includeGroupAndSubgroups("org.jetbrains.kotlin") }
        }

        if (includeKotlinIntellijDependencies) {
          // Publications used by IJ
          // https://kotlinlang.slack.com/archives/C7L3JB43G/p1757001642402909
          maven("$kotlinRepositoryBase/intellij-dependencies/") {
            content {
              includeGroupAndSubgroups("com.jetbrains")
              includeGroupAndSubgroups("org.jetbrains")
            }
          }
        }

        if (!forPlugins) {
          // Central rate limits too often. Only these repositories serve Kotlin dev versions.
          val devRepositories: Set<ArtifactRepository> =
            setOfNotNull(overrideRepository, localRepository, kotlinBootstrap)

          // A repository named in exclusiveContent only serves content that matches the filter.
          // The override and local repositories also hold other artifacts, such as Metro's own.
          configureEach {
            if (this !in devRepositories) {
              content {
                excludeVersionByRegex(
                  """org\.jetbrains\.kotlin(\..*)?""",
                  ".*",
                  """.+-dev(?:-.+)?""",
                )
              }
            }
          }
        }
      }

      if (usePluginPortal) {
        gradlePluginPortal().content(pluginPortalContent)
      }

      if (!forPlugins && includeIdeStarter) {
        maven("https://www.jetbrains.com/intellij-repository/releases")
        maven("https://www.jetbrains.com/intellij-repository/snapshots")
        maven("https://cache-redirector.jetbrains.com/intellij-dependencies")
      }

      if (!forPlugins || includePluginMavenCentral) {
        mavenCentral {
          content(metroMavenCentralContent)
          if (buildLogic) {
            // The Central mirror serves the Kotlin Gradle plugin's dependencies.
            content { excludeGroup("org.jetbrains.kotlin") }
          }
        }
      }
    }

    pluginManagement.repositories { addMetroRepositories(forPlugins = true) }
    dependencyResolutionManagement.repositories { addMetroRepositories(forPlugins = false) }
  }
