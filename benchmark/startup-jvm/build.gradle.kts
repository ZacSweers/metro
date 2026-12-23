// Copyright (C) 2025 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
plugins {
  alias(libs.plugins.kotlin.jvm)
  alias(libs.plugins.jmh)
}

dependencies { jmh(project(":app:component")) }

// Both JVM targets compile the same workloads against the original component.
val phases = rootProject.file("app/component/startup-phases.txt")

kotlin.sourceSets.named("jmh") {
  val workloads =
    if (phases.isFile) {
      phases.readLines()
    } else {
      listOf("jmh")
    }
  kotlin.setSrcDirs(workloads.map { rootProject.file("startup-jvm/src/$it/kotlin") })
}

jmh {
  // Let each method choose its own warmup, measurement and fork counts.
  resultFormat = "JSON"
  jvmArgs =
    listOf(
      "-Dmetro.benchmark.runtimeTraceDir=${rootProject.layout.projectDirectory.dir("app/component/build/metro-runtime-traces").asFile.absolutePath}",
    )
}
