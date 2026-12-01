// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
import org.jetbrains.kotlin.compiler.plugin.devkit.DevKitPropertiesDsl
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension

fun DevKitPropertiesDsl<*>.configure() {
  cliVersions("2.3.0")
  ideaVersions("261")
  useLatestBootstrap()
  val testVersion =
    project.providers
      .gradleProperty("metro.testCompilerVersion")
      .orElse(project.providers.gradleProperty("kotlin_version"))
      .orNull

  if (testVersion != null) defaultTestVersion(testVersion)

  pluginId.set("dev.zacsweers.metro.compiler")
}

fun KotlinMultiplatformExtension.configureJavaLikeSourceSets() = sourceSets.apply {
  commonMain {
    kotlin.setSrcDirs(listOf("src/main/kotlin"))
    resources.setSrcDirs(listOf("src/main/resources"))
  }

  commonTest {
    kotlin.setSrcDirs(listOf("src/test/kotlin"))
    resources.setSrcDirs(listOf("src/test/data"))
  }
}
