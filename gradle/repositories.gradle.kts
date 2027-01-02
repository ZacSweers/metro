// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0

import java.net.URI

val metroMavenCentralMirrorUrl = "https://maven-central.storage-download.googleapis.com/maven2/"
val metroGradlePluginPortalMirrorUrl =
  "https://cache-redirector.jetbrains.com/plugins.gradle.org/m2"

// Use the same groups on Central and its mirror across all builds. Keep IntelliJ Platform
// artifacts on JetBrains repositories so a rate limit on Central can't block them.
val metroMavenCentralContent =
  Action<InclusiveRepositoryContentDescriptor> {
    includeGroupAndSubgroups("aopalliance")
    includeGroupAndSubgroups("at.yawk.lz4")
    includeGroupAndSubgroups("ch.randelshofer")
    includeGroupAndSubgroups("co.touchlab")
    includeGroupAndSubgroups("com.almworks")
    includeGroupAndSubgroups("com.amazon.ion")
    includeGroupAndSubgroups("com.autonomousapps")
    includeGroupAndSubgroups("com.charleskorn")
    includeGroupAndSubgroups("com.dropbox")
    includeGroupAndSubgroups("com.dynatrace.hash4j")
    includeGroupAndSubgroups("com.esotericsoftware")
    includeGroupAndSubgroups("com.fasterxml")
    includeGroup("com.google")
    includeGroup("com.google.android")
    includeGroup("com.google.api.grpc")
    includeGroupAndSubgroups("com.google.auto")
    includeGroupAndSubgroups("com.google.code")
    includeGroupAndSubgroups("com.google.crypto")
    includeGroupAndSubgroups("com.google.dagger")
    includeGroupAndSubgroups("com.google.devtools")
    includeGroupAndSubgroups("com.google.errorprone")
    includeGroupAndSubgroups("com.google.flatbuffers")
    includeGroupAndSubgroups("com.google.googlejavaformat")
    includeGroupAndSubgroups("com.google.guava")
    includeGroupAndSubgroups("com.google.inject")
    includeGroupAndSubgroups("com.google.j2objc")
    includeGroupAndSubgroups("com.google.jimfs")
    includeGroupAndSubgroups("com.google.re2j")
    includeGroupAndSubgroups("com.google.testparameterinjector")
    includeGroupAndSubgroups("com.google.truth")
    includeGroupAndSubgroups("com.googlecode")
    includeGroupAndSubgroups("com.gradleup")
    includeGroupAndSubgroups("com.h2database")
    includeGroupAndSubgroups("com.ibm")
    includeGroupAndSubgroups("com.jakewharton")
    includeGroupAndSubgroups("com.miglayout")
    includeGroupAndSubgroups("com.palantir")
    includeGroupAndSubgroups("com.slack")
    includeGroupAndSubgroups("com.squareup")
    includeGroupAndSubgroups("com.sun")
    includeGroupAndSubgroups("com.thoughtworks.xstream")
    includeGroupAndSubgroups("com.vanniktech")
    includeGroupAndSubgroups("com.willowtreeapps")
    includeGroupAndSubgroups("commons-codec")
    includeGroupAndSubgroups("commons-io")
    includeGroupAndSubgroups("commons-logging")
    includeGroupAndSubgroups("de.cketti.unicode")
    includeGroupAndSubgroups("dev.drewhamilton")
    includeGroupAndSubgroups("dk.brics")
    includeGroupAndSubgroups("io.github")
    includeGroup("io.grpc")
    includeGroupAndSubgroups("io.insert-koin")
    includeGroupAndSubgroups("io.ktor")
    includeGroupAndSubgroups("io.netty")
    includeGroup("io.opencensus")
    includeGroupAndSubgroups("io.opentelemetry")
    includeGroupAndSubgroups("io.outfoxx")
    includeGroup("io.perfmark")
    includeGroupAndSubgroups("io.qameta.allure")
    includeGroupAndSubgroups("io.smallrye")
    includeGroupAndSubgroups("io.undertow")
    includeGroupAndSubgroups("it.krzeminski")
    includeGroupAndSubgroups("jakarta")
    includeGroupAndSubgroups("javax")
    includeGroupAndSubgroups("jaxen")
    includeGroupAndSubgroups("junit")
    includeGroupAndSubgroups("me.tatarka")
    includeGroupAndSubgroups("net.bytebuddy")
    includeGroupAndSubgroups("net.java")
    includeGroupAndSubgroups("net.ltgt")
    includeGroupAndSubgroups("net.sf")
    includeGroupAndSubgroups("net.thauvin")
    includeGroupAndSubgroups("one.util")
    includeGroupAndSubgroups("org.abego.treelayout")
    includeGroupAndSubgroups("org.antlr")
    includeGroupAndSubgroups("org.apache")
    includeGroupAndSubgroups("org.apiguardian")
    includeGroupAndSubgroups("org.assertj")
    includeGroupAndSubgroups("org.atteo")
    includeGroupAndSubgroups("org.bidib.com.github.markusbernhardt")
    includeGroupAndSubgroups("org.bitbucket")
    includeGroupAndSubgroups("org.bouncycastle")
    includeGroupAndSubgroups("org.checkerframework")
    includeGroupAndSubgroups("org.codehaus")
    includeGroupAndSubgroups("org.commonmark")
    includeGroupAndSubgroups("org.conscrypt")
    includeGroupAndSubgroups("org.eclipse")
    includeGroupAndSubgroups("org.freemarker")
    includeGroupAndSubgroups("org.glassfish")
    includeGroupAndSubgroups("org.hamcrest")
    includeGroupAndSubgroups("org.hdrhistogram")
    includeGroupAndSubgroups("org.imgscalr")
    includeGroupAndSubgroups("org.javadelight")
    includeGroupAndSubgroups("org.jboss")
    includeGroupAndSubgroups("org.jdom")
    includeGroupAndSubgroups("org.jsoup")
    includeGroupAndSubgroups("org.jspecify")
    includeGroupAndSubgroups("org.junit")
    includeGroupAndSubgroups("org.jvnet")
    includeGroupAndSubgroups("org.kodein.di")
    includeGroupAndSubgroups("org.kodein.type")
    includeGroupAndSubgroups("org.lz4")
    includeGroupAndSubgroups("org.mockito")
    includeGroupAndSubgroups("org.mozilla")
    includeGroupAndSubgroups("org.openjdk")
    includeGroupAndSubgroups("org.opentest4j")
    includeGroupAndSubgroups("org.ow2")
    includeGroupAndSubgroups("org.rauschig")
    includeGroupAndSubgroups("org.robolectric")
    includeGroupAndSubgroups("org.slf4j")
    includeGroupAndSubgroups("org.snakeyaml")
    includeGroupAndSubgroups("org.sonatype")
    includeGroupAndSubgroups("org.springframework")
    includeGroupAndSubgroups("org.swinglabs")
    includeGroupAndSubgroups("org.tensorflow")
    includeGroupAndSubgroups("org.tukaani")
    includeGroupAndSubgroups("org.vafer")
    includeGroupAndSubgroups("org.wildfly")
    includeGroupAndSubgroups("org.yaml")
    includeGroupAndSubgroups("oro")
    includeGroupAndSubgroups("software")
    includeGroupAndSubgroups("tools.jackson")
    includeGroupAndSubgroups("xmlpull")
  }

// An exclusive rule would also block a local build or a JetBrains-patched dependency.
fun RepositoryHandler.includeGroups(
  vararg repositories: ArtifactRepository,
  shared: Boolean,
  groups: Action<InclusiveRepositoryContentDescriptor>,
) {
  if (shared) {
    repositories.forEach { it.content(groups) }
  } else {
    exclusiveContent {
      forRepositories(*repositories)
      filter(groups)
    }
  }
}

// Keep both endpoints in the same filter without changing their search order.
fun RepositoryHandler.filterMavenCentral(
  mirror: MavenArtifactRepository,
  central: MavenArtifactRepository?,
  localMetro: Boolean,
  intellijPlatform: Boolean,
) {
  val repositories = listOfNotNull(mirror, central).toTypedArray()
  exclusiveContent {
    forRepositories(*repositories)
    filter(metroMavenCentralContent)
  }

  includeGroups(*repositories, shared = localMetro) {
    includeGroupAndSubgroups("dev.zacsweers")
  }

  // IntelliJ publishes patched versions of these libraries in its own repositories.
  includeGroups(*repositories, shared = intellijPlatform) {
    includeGroupAndSubgroups("com.github")
    includeGroupAndSubgroups("com.google.protobuf")
    includeGroupAndSubgroups("com.jgoodies")
  }

  // Kotlin dev builds and IDE dependencies also resolve from JetBrains.
  for (repository in repositories) {
    repository.content {
      includeGroupAndSubgroups("org.jetbrains")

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
  }
}

val metroMavenCentralRepositories =
  Action<RepositoryHandler> {
    filterMavenCentral(
      maven(metroMavenCentralMirrorUrl),
      mavenCentral(),
      localMetro = false,
      intellijPlatform = true,
    )
  }

val metroGoogleRepository =
  Action<RepositoryHandler> {
    exclusiveContent {
      forRepository { google() }
      filter {
        includeGroupAndSubgroups("androidx")
        includeGroupAndSubgroups("com.android")
        // The IntelliJ Platform plugin downloads com.google.android.studio from its own repository.
        includeGroupAndSubgroups("com.google.android.material")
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

    fun InclusiveRepositoryContentDescriptor.includePlugin(
      id: String,
      module: String,
      group: String = id,
    ) {
      includeModule(id, "$id.gradle.plugin")
      includeModule(group, module)
    }

    val pluginPortalContent =
      Action<InclusiveRepositoryContentDescriptor> {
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
      val useIdeStarter = !forPlugins && includeIdeStarter
      val overrideRepository = firstMavenRepository?.let { maven(it) }

      // Prefer the mirror to avoid Maven Central rate limits and outages.
      val centralMirror = maven(metroMavenCentralMirrorUrl)

      if (!forPlugins || !buildLogic) {
        metroGoogleRepository.execute(this)
      }

      val usePluginPortal = forPlugins || buildLogic
      val portalMirror =
        if (usePluginPortal) {
          maven(metroGradlePluginPortalMirrorUrl)
        } else {
          null
        }

      val localRepository =
        if (includeMavenLocal) {
          mavenLocal()
        } else {
          null
        }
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
          val dependencies = maven("$kotlinRepositoryBase/intellij-dependencies/")
          dependencies.content { includeGroupAndSubgroups("org.jetbrains") }
          includeGroups(dependencies, shared = useIdeStarter) {
            includeGroupAndSubgroups("com.jetbrains")
          }
        }

        if (!forPlugins) {
          // Central rate limits too often. Only these repositories serve Kotlin dev versions.
          val devRepositories: Set<ArtifactRepository> =
            setOfNotNull(overrideRepository, localRepository, kotlinBootstrap)

          // Keep local Metro publications eligible alongside Kotlin dev builds.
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

      if (portalMirror != null) {
        val portal = gradlePluginPortal()
        exclusiveContent {
          forRepositories(portalMirror, portal)
          filter(pluginPortalContent)
        }
      }

      if (useIdeStarter) {
        maven("https://www.jetbrains.com/intellij-repository/releases")
        maven("https://www.jetbrains.com/intellij-repository/snapshots")
        maven("https://cache-redirector.jetbrains.com/intellij-dependencies")
      }

      val central =
        if (!forPlugins || includePluginMavenCentral) {
          mavenCentral()
        } else {
          null
        }
      if (buildLogic) {
        // The Central mirror serves the Kotlin Gradle plugin's dependencies.
        central?.content { excludeGroup("org.jetbrains.kotlin") }
      }

      filterMavenCentral(
        centralMirror,
        central,
        localMetro = localRepository != null || overrideRepository != null,
        intellijPlatform = useIdeStarter,
      )
    }

    pluginManagement.repositories { addMetroRepositories(forPlugins = true) }
    dependencyResolutionManagement.repositories { addMetroRepositories(forPlugins = false) }
  }
