// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
import dev.drewhamilton.poko.gradle.PokoFirIdeMode
import org.gradle.api.artifacts.ExternalDependency

plugins {
  alias(libs.plugins.kotlin.jvm)
  alias(libs.plugins.kotlin.plugin.serialization)
  alias(libs.plugins.poko)
  alias(libs.plugins.jmh)
  id("metro.publish")
}

metroArtifact {
  artifactId.set("metro-common")
  name.set("Metro Common")
}

poko {
  firIdeMode.set(PokoFirIdeMode.NONE)
}

kotlin {
  compilerOptions {
    freeCompilerArgs.addAll("-Xreturn-value-checker=full", "-Xcontext-parameters")
    // This module compiles at language version 2.3.
    // Explicit backing fields need this flag before 2.4.
    freeCompilerArgs.add("-Xexplicit-backing-fields")
    optIn.add("kotlin.contracts.ExperimentalContracts")
    optIn.add("dev.zacsweers.metro.graph.ExperimentalMetroGraphApi")
  }
}

project.afterEvaluate {
  configurations.named("implementation") {
    dependencies.removeIf { it is ExternalDependency && it.group == "dev.drewhamilton.poko" }
  }
}

dependencies {
  api(project(":graphs"))
  compileOnly(libs.kotlin.compiler)
  compileOnly(libs.kotlin.stdlib)
  compileOnly(libs.poko.annotations)
  compileOnly(libs.androidx.collection)
  compileOnly(libs.androidx.tracing)

  implementation(libs.okio)
  implementation(libs.kotlinx.serialization.json)

  testImplementation(libs.kotlin.compiler)
  testImplementation(libs.androidx.collection)
  testImplementation(libs.androidx.tracing)
  testImplementation(libs.poko.annotations)
  testImplementation(libs.junit)
  testImplementation(libs.kotlin.test)
  testImplementation(libs.truth)

  jmh(libs.kotlin.compiler)
  jmh(libs.androidx.collection)
  jmh(libs.androidx.tracing)
  jmh(libs.poko.annotations)
}

// Reuse the unit tests' graph models and workloads without pulling in their test suites.
val graphBenchmarkFixtures =
  fileTree("src/test/kotlin") {
    include("**/StringTypeKey.kt")
    include("**/StringContextualTypeKey.kt")
    include("**/StringBinding.kt")
    include("**/StringBindingStack.kt")
    include("**/StringGraph.kt")
    include("**/GraphWorkload.kt")
    include("**/CycleGraphWorkload.kt")
  }

tasks.named<org.jetbrains.kotlin.gradle.tasks.KotlinCompile>("compileJmhKotlin") {
  source(graphBenchmarkFixtures)
}

jmh {
  warmupIterations = 4
  iterations = 10
  fork = 2
  resultFormat = "JSON"
  if (providers.gradleProperty("metro.jmh.profileGc").isPresent) {
    profilers.add("gc")
  }
}
