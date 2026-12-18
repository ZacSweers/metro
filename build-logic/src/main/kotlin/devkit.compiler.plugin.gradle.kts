// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
plugins {
  kotlin("compiler.plugin.devkit.compiler-plugin")
}

pluginDevKit { configure() }

kotlin { configureJavaLikeSourceSets() }

// DevKit's `writeJarIndex` expands the jars of the `includedDependencies` configuration, both
// when the configuration cache stores its state and when the task runs. On a fresh checkout,
// the local project jars in that configuration don't exist yet. Any invocation that builds the
// compiler jar then fails with "Cannot expand ZIP".
//
// The prepare task builds exactly the jars `writeJarIndex` reads, and `writeJarIndex` depends
// on it, so the jars exist before the task expands them. This also covers composite builds that
// include this one (samples, benchmark, ide-integration-tests), which build the compiler jar
// without a separate warm-up invocation.
//
// The configuration cache stores task inputs before any task can run, so a build with the cache
// enabled still needs the prepare task as a separate warm-up invocation first (CI does this in
// scripts/run-ci-gradle.sh). Remove all of this when the DevKit computes the index from an input
// it declares on the task.
val prepareWriteJarIndexDependencies =
  tasks.register("prepareWriteJarIndexDependencies") {
    // A configuration's files carry the build dependencies of its local artifacts. This input
    // therefore builds exactly the jars `writeJarIndex` reads: compiler-compat's default-version
    // variant, metro-common, graphs, and the runtime composite build's JVM jar.
    inputs.files(configurations.matching { it.name == "includedDependencies" })
  }

tasks
  .matching { it.name == "writeJarIndex" }
  .configureEach {
    dependsOn(prepareWriteJarIndexDependencies)
  }
