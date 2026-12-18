// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
import org.jetbrains.kotlin.compiler.plugin.devkit.BetaAndRc
import org.jetbrains.kotlin.compiler.plugin.devkit.DevKitPropertiesDsl
import org.jetbrains.kotlin.compiler.plugin.devkit.DevKitTestTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension

fun <T : DevKitTestTarget> DevKitPropertiesDsl<T>.configure() {
  pluginId.set("dev.zacsweers.metro.compiler")

  // Pinned versions go through this property, both from CI's bootstrap job and locally. It's read
  // before the CI gate below so a single-version CI run registers its pinned version too.
  project.providers.gradleProperty("kotlin_version").orNull?.let { version ->
    registerTestVersion(version)
    return
  }

  // CI jobs set METRO_TEST_SINGLE_VERSION to test one Kotlin version at a time.
  val singleVersionCi = project.providers.environmentVariable("METRO_TEST_SINGLE_VERSION").isPresent
  if (singleVersionCi) return

  cliVersions("2.3.0", betaAndRc = BetaAndRc.NONE)
  cliVersions("2.5.20", betaAndRc = BetaAndRc.LATEST)
  ideaVersions("261")
  testAgainst("2.5.20-dev-6103", forIde = false)
}

// Registers `version` as a CLI version and makes it the default test version.
//
// DevKit's `testAgainst` and `defaultTestVersion` treat every dev version as an IDE version.
// The dev builds Metro pins are Kotlin bootstrap builds, which are CLI versions. Registering the
// version here also pins the exact build CI tests against. `useLatestBootstrap` resolves whatever
// build JetBrains published most recently, so each run can test a different compiler.
//
// The default test target is set directly. `defaultTestVersion` would call `testAgainst` again
// with the IDE default. The Gradle-plugin DSL returns null for IDE versions. A null value would
// clear the default test target.
private fun <T : DevKitTestTarget> DevKitPropertiesDsl<T>.registerTestVersion(version: String) {
  val target = testAgainst(version, forIde = false)
  defaultTestTarget.set(requireNotNull(target))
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
