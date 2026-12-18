// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
import org.jetbrains.kotlin.compiler.plugin.devkit.BetaAndRc
import org.jetbrains.kotlin.compiler.plugin.devkit.DevKitPropertiesDsl
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension

fun DevKitPropertiesDsl<*>.configure() {
  pluginId.set("dev.zacsweers.metro.compiler")

  // CI jobs set METRO_TEST_SINGLE_VERSION to test one Kotlin version at a time.
  val singleVersionCi = project.providers.environmentVariable("METRO_TEST_SINGLE_VERSION").isPresent
  if (singleVersionCi) return

  project.providers.gradleProperty("kotlin_version").orNull?.let {
    defaultTestVersion(it)
    return
  }

  cliVersions("2.3.0", betaAndRc = BetaAndRc.NONE)
  cliVersions("2.5.20", betaAndRc = BetaAndRc.LATEST)
  ideaVersions("261")
  testAgainst("2.5.20-dev-6103", forIde = false)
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
