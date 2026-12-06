import org.jetbrains.kotlin.tooling.core.KotlinToolingVersion

// Copyright (C) 2025 Zac Sweers
// SPDX-License-Identifier: Apache-2.0

plugins {
  id("devkit.compiler.library")
}

buildConfig {
  sourceSets.named("commonTestFixtures") {
    packageName("dev.zacsweers.metro.compiler.test")
    useKotlinOutput {
      internalVisibility = true
      topLevelConstants = true
    }
    buildConfigField("String", "JVM_TARGET", libs.versions.jvmTarget.map { "\"$it\"" })
  }
}

pluginDevKit {
  testDataLibraries {
    common(project(":runtime"))
    // Coroutines' JS implementation depends on atomicfu.
    register("runtimeCoroutines") { common(project(":runtime-coroutines")) }
    register("tracing") { jvm(project(":metro-trace")) }
    register("anvil", isTransitive = false) {
      jvm(libs.anvil.annotations)
      jvm(libs.anvil.annotations.optional)
    }
    register("kiAnvil", isTransitive = false) {
      jvm(libs.kotlinInject.anvil.runtime)
      jvm(libs.kotlinInject.runtime)
    }
    // include transitive in this case to grab compose and circuit runtimes
    register("circuit") {
      common(libs.circuit.runtime.presenter)
      common(libs.circuit.runtime.ui)
      common(libs.circuit.codegenAnnotations)
      common(libs.circuit.serialization)
      common(libs.circuit.subcircuit)
      js(libs.compose.ui)
      js(libs.kotlinInject.anvil.runtime.optional)
      js(libs.kotlinInject.runtime)
      js(libs.kotlinx.browser)
    }
    // include transitive in this case to grab jakarta and javax
    register("dagger") {
      jvm(libs.dagger.runtime)
    }
    register("daggerInterop") { jvm(project(":interop-dagger")) }
    register("hiltCore", isTransitive = false) {
      jvm(libs.hilt.core)
    }
    // include transitive in this case to grab jakarta and javax
    register("guice") {
      jvm(project(":interop-guice"))
      jvm(libs.guice)
    }
  }
}

kotlin.sourceSets {
  commonTest {
    kotlin.setSrcDirs(listOf("src/commonTest/kotlin"))
  }
  commonTestFixtures {
    kotlin.setSrcDirs(listOf("src/test/kotlin"))
    dependencies {
      implementation(kotlin("compose-compiler-plugin"))
      implementation(kotlin("serialization-compiler-plugin"))
      implementation(project(":compiler"))
      implementation(project(":compiler-compat"))
      compileOnly(project(":metro-common"))
      implementation(libs.kotlinx.serialization.json)
      runtimeOnly(libs.ksp.symbolProcessing)
      implementation(libs.ksp.symbolProcessing.aaEmbeddable)
      implementation(libs.ksp.symbolProcessing.commonDeps)
      implementation(libs.ksp.symbolProcessing.api)
      implementation(libs.dagger.compiler)
      implementation(libs.hilt.compiler)
      implementation(libs.hilt.core)
      // Anvil KSP processors, only needs to be on the classpath at runtime since they're loaded via
      // ServiceLoader
      runtimeOnly(libs.anvil.kspCompiler)
    }
  }
}

val excludeJsBoxTests = providers.gradleProperty("metro.excludeJsBoxTests").isPresent

val largeTestMode = providers.gradleProperty("metro.enableLargeTests").isPresent

// Heap tuning must not change test selection. Large-test mode still selects only stress tests.
val compilerTestHeapSize =
  providers.gradleProperty("metro.compilerTestHeapSize").orElse(if (largeTestMode) "5g" else "2g")

val compilerTestParallelism =
  providers.gradleProperty("metro.compilerTestParallelism").map(String::toInt)

val compilerTestUseParallelGc =
  providers
    .gradleProperty("metro.compilerTestUseParallelGc")
    .map(String::toBooleanStrict)
    .orElse(false)

val testOmitRedundantMirrors = providers.gradleProperty("metro.testOmitRedundantMirrors").orNull

pluginDevKit.testAgainst.configureEach {
  testTask {
    val updateTestData = providers.gradleProperty("updateTestData").isPresent
    val debugCompilerTests = providers.gradleProperty("metro.debugCompilerTests").isPresent
    // Golden updates and debugging need a fresh test JVM on every invocation.
    outputs.upToDateWhen { !updateTestData && !debugCompilerTests && !debug }
    outputs.doNotCacheIf("Golden updates or compiler debugging requested") {
      updateTestData || debugCompilerTests || debug
    }

    // FULL_JDK tests and KSP use the selected test JDK during compilation.
    inputs.property("testJavaRuntimeVersion", javaLauncher.map { it.metadata.javaRuntimeVersion })
    inputs.property("testJvmVersion", javaLauncher.map { it.metadata.jvmVersion })
    inputs.property("testJavaVendor", javaLauncher.map { it.metadata.vendor })
    inputs.property("operatingSystem", providers.systemProperty("os.name"))
    inputs.property("architecture", providers.systemProperty("os.arch"))
    inputs.property("ci", environment["CI"]?.toString().orEmpty())
    // The JVM reads these options directly from its environment.
    for (variable in listOf("JAVA_TOOL_OPTIONS", "JDK_JAVA_OPTIONS", "_JAVA_OPTIONS")) {
      inputs.property(variable, environment[variable]?.toString().orEmpty())
    }
    maxParallelForks = 1
    compilerTestParallelism.orNull?.let { parallelism ->
      require(parallelism > 0) { "metro.compilerTestParallelism must be positive: $parallelism" }
      // JUnit can otherwise add worker threads when compiler tests block.
      systemProperty("junit.jupiter.execution.parallel.config.strategy", "fixed")
      systemProperty("junit.jupiter.execution.parallel.config.fixed.parallelism", parallelism)
      systemProperty("junit.jupiter.execution.parallel.config.fixed.max-pool-size", parallelism)
      systemProperty("junit.jupiter.execution.parallel.config.fixed.saturate", true)
    }

    // Inspo from https://youtrack.jetbrains.com/issue/KT-83440
    minHeapSize = "512m"
    maxHeapSize = compilerTestHeapSize.get()
    if (compilerTestUseParallelGc.get()) {
      jvmArgs("-XX:+UseParallelGC")
    }
    jvmArgs(
      "-ea",
      "-XX:+UseCodeCacheFlushing",
      "-XX:ReservedCodeCacheSize=256m",
      "-XX:CICompilerCount=2",
      "-Djna.nosys=true",
    )

    if (debugCompilerTests) {
      testLogging {
        showStandardStreams = true
        showStackTraces = true

        // Set options for log level LIFECYCLE
        events("started", "passed", "failed", "skipped")
        setExceptionFormat("short")

        // Setting this to 0 (the default is 2) will display the test executor that each test is
        // running on.
        displayGranularity = 0
      }

      val outputDir = isolated.rootProject.projectDirectory.dir("tmp").asFile.apply { mkdirs() }

      jvmArgs(
        "-XX:+HeapDumpOnOutOfMemoryError", // Produce a heap dump when an OOM occurs
        "-XX:+CrashOnOutOfMemoryError", // Produce a crash report when an OOM occurs
        "-XX:+UseGCOverheadLimit",
        "-XX:GCHeapFreeLimit=10",
        "-XX:GCTimeLimit=20",
        "-XX:HeapDumpPath=$outputDir",
        "-XX:ErrorFile=$outputDir",
      )
    }

    if (testOmitRedundantMirrors?.toBooleanStrictOrNull() != true) {
      filter {
        excludeTestsMatching(
          "dev.zacsweers.metro.compiler.*.OmitRedundantMirrorsIrOnlyClassesBoxTestGenerated*",
        )
      }
    }

    if (largeTestMode) {
      filter { includeTestsMatching("*StressTest*") }
    } else {
      filter { excludeTestsMatching("*StressTest*") }
    }
    if (excludeJsBoxTests) {
      filter {
        excludeTestsMatching("dev.zacsweers.metro.compiler.*.JsBoxTestGenerated*")
        excludeTestsMatching("dev.zacsweers.metro.compiler.*.JsFastInitBoxTestGenerated*")
        excludeTestsMatching(
          "dev.zacsweers.metro.compiler.*.JsContributionProvidersBoxTestGenerated*",
        )
      }
    }

    // TODO see if DevKit configures these inputs properly!
    //      val d8EnvSpec = project.the<D8EnvSpec>()
    //      val d8Setup = d8EnvSpec.run { project.d8SetupTaskProvider }
    //      dependsOn(d8Setup)
    //      // D8 can load support files from its installation directory.
    //      inputs
    //        .files(d8Setup)
    //        .withPropertyName("d8Distribution")
    //        .withPathSensitivity(PathSensitivity.RELATIVE)
    //      inputs.property("d8ExecutableName", d8EnvSpec.executable.map { File(it).name })

    systemProperty("metro.shortLocations", "true")
    testOmitRedundantMirrors?.let { systemProperty("metro.testOmitRedundantMirrors", it) }
  }
}

// kotlinx-serialization-compiler-plugin-for-ide declares these dependencies, even though it embeds
// them
val UNPUBLISHED_SERIALIZATION_DEPENDENCIES =
  setOf(
    "kotlinx-serialization-compiler-plugin.cli",
    "kotlinx-serialization-compiler-plugin.common",
    "kotlinx-serialization-compiler-plugin.k1",
    "kotlinx-serialization-compiler-plugin.k2",
    "kotlinx-serialization-compiler-plugin.backend",
  )

dependencies.components.withModule(
  "org.jetbrains.kotlin:kotlinx-serialization-compiler-plugin-for-ide",
) {
  allVariants {
    withDependencies {
      removeAll { it.name in UNPUBLISHED_SERIALIZATION_DEPENDENCIES }
    }
  }
}

pluginDevKit {
  generateTestsEnabled = true

  versionHierarchy {
    split("DiagnosticsByFile") {
      it < KotlinToolingVersion("2.4.0") && it != KotlinToolingVersion("2.3.21")
    }
    splitDev(2, 3, 20)
  }
}

tasks.register("printTestVersions") {
  description =
    """Prints the Kotlin versions registered for tests, one tab-separated "<version> <cli|ide>" pair on each line."""
  val versionLines =
    pluginDevKit.testAgainst
      .map { it.version to it.forIde }
      .sortedBy { it.first }
      .map { (version, forIde) -> "$version\t${if (forIde) "ide" else "cli"}" }

  outputs.upToDateWhen { false }
  doLast { versionLines.forEach(::println) }
}
