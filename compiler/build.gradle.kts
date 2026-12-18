// Copyright (C) 2024 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
import dev.drewhamilton.poko.gradle.PokoFirIdeMode
import dev.zacsweers.metro.gradle.RequiresIdeSupport

// Bootstrap: add the Metro compiler plugin JAR to the buildscript classpath from Maven Central.
// Buildscript resolution is NOT subject to project-level composite build dependency substitution,
// which avoids the circular task dependency (compileKotlin → shadowJar → compileKotlin) that
// occurs when Gradle substitutes dev.zacsweers.metro:compiler with project(:compiler).
buildscript {
  val bootstrapVersion =
    extra.properties["METRO_BOOTSTRAP_VERSION"]?.toString()
      ?: error("METRO_BOOTSTRAP_VERSION not set in gradle.properties")
  dependencies {
    classpath("dev.zacsweers.metro:compiler:$bootstrapVersion") { isTransitive = false }
  }
}

plugins {
  id("devkit.compiler.plugin")
  alias(libs.plugins.kotlin.plugin.serialization)
  alias(libs.plugins.poko)
  alias(libs.plugins.wire)
  id("metro.publish")
  // apply false to put metro on the classpath. Conditionally applied below.
  alias(libs.plugins.metro)
}

metroArtifact {
  artifactId.set("compiler")
  name.set("Metro Compiler")
}

metro {
  @OptIn(RequiresIdeSupport::class) generateAssistedFactories.set(true)
}

poko {
  firIdeMode.set(PokoFirIdeMode.NONE)
}

kotlin.compilerOptions.optIn.add("dev.zacsweers.metro.graph.ExperimentalMetroGraphApi")

// Extract the bootstrap compiler JAR from the buildscript classpath
val bootstrapVersion = extra.properties["METRO_BOOTSTRAP_VERSION"]?.toString()!!
val bootstrapJar =
  buildscript.configurations.getByName("classpath").files.single {
    it.name == "compiler-$bootstrapVersion.jar"
  }

configurations
  .matching { it.name.startsWith("kotlinCompilerPluginClasspath") }
  .configureEach {
    exclude(group = "dev.zacsweers.metro", module = "compiler")
    dependencies.add(project.dependencies.create(files(bootstrapJar)))
  }

buildConfig {
  generateAtSync = true
  packageName("dev.zacsweers.metro.compiler")
  kotlin {
    useKotlinOutput {
      internalVisibility = true
      topLevelConstants = true
    }
  }
  sourceSets.named("main") {
    buildConfigField<String>(
      "METRO_VERSION",
      providers.gradleProperty("VERSION_NAME"),
    )
    buildConfigField<String>("PLUGIN_ID", pluginDevKit.pluginId)
    // Metadata version written into Metro's custom metadata.
    buildConfigField("Int", "METADATA_VERSION", 1)
  }
  sourceSets.named("test") {
    buildConfigField("String", "JVM_TARGET", libs.versions.jvmTarget.map { "\"$it\"" })
  }
}

pluginDevKit {
  versionHierarchy {
    split("2.5.20-dev-6103")
  }
  generateTestsEnabled = false
  componentRegistrar = "dev.zacsweers.metro.compiler.MetroCompilerPluginRegistrar"
  commandLineProcessor = "dev.zacsweers.metro.compiler.MetroCommandLineProcessor"
}

val compilerFixtureClasspath =
  configurations.create("compilerFixtureClasspath") {
    isCanBeConsumed = false
    attributes { attribute(Usage.USAGE_ATTRIBUTE, objects.named(Usage.JAVA_RUNTIME)) }
  }

pluginDevKit.testAgainst.configureEach {
  testTask {
    val fixtureFiles = compilerFixtureClasspath.incoming.files
    inputs
      .files(fixtureFiles)
      .withPropertyName("compilerFixtureClasspath")
      .withNormalizer(ClasspathNormalizer::class)
    jvmArgumentProviders.add(
      CommandLineArgumentProvider {
        listOf("-Dmetro.compilerFixtureClasspath=" + fixtureFiles.asPath)
      },
    )
    maxParallelForks =
      providers
        .gradleProperty("metro.legacyCompilerTestMaxParallelForks")
        .map(String::toInt)
        .getOrElse(Runtime.getRuntime().availableProcessors() * 2)
    systemProperty("metro.buildDir", project.layout.buildDirectory.asFile.get().absolutePath)
    systemProperty("metro.diagnosticsRenderMode", "PLAIN")
    providers.gradleProperty("metro.testOmitRedundantMirrors").orNull?.let {
      systemProperty("metro.testOmitRedundantMirrors", it)
    }
    useJUnit()
  }
}

val diagnosticsDocsFile = rootProject.layout.projectDirectory.file("docs/diagnostics.md")

// The compiler module's stdlib, kotlin-compiler, and embedded dependencies are compileOnly
// (kotlinc or the shadow jar provides them at runtime), so the doc generator needs them added
// back for plain JavaExec. metro-common hosts the MetroDiagnosticId registry.
val diagnosticsDocsRuntime =
  configurations.create("diagnosticsDocsRuntime") {
    isCanBeConsumed = false
  }

dependencies {
  diagnosticsDocsRuntime(libs.kotlin.stdlib)
  diagnosticsDocsRuntime(libs.kotlin.compiler)
  diagnosticsDocsRuntime(project(":metro-common"))
  diagnosticsDocsRuntime(libs.androidx.collection)

  compilerFixtureClasspath(libs.metro.interop.dagger)
  compilerFixtureClasspath(libs.anvil.annotations)
}

val diagnosticsDocsMainCompilation = pluginDevKit.defaultTestTarget.get().mainCompilation
val diagnosticsDocsClasspath =
  diagnosticsDocsMainCompilation.output.allOutputs +
    diagnosticsDocsMainCompilation.runtimeDependencyFiles +
    diagnosticsDocsRuntime

val generateDiagnosticsDocs =
  tasks.register<JavaExec>("generateDiagnosticsDocs") {
    group = "documentation"
    description = "Generates docs/diagnostics.md from the MetroErrorCode registry."
    classpath = diagnosticsDocsClasspath
    mainClass.set("dev.zacsweers.metro.compiler.diagnostics.DiagnosticsDocGenerator")
    args(diagnosticsDocsFile.asFile.absolutePath)
  }

val checkDiagnosticsDocs =
  tasks.register<JavaExec>("checkDiagnosticsDocs") {
    group = "verification"
    description = "Verifies docs/diagnostics.md is up to date with the MetroErrorCode registry."
    classpath = diagnosticsDocsClasspath
    mainClass.set("dev.zacsweers.metro.compiler.diagnostics.DiagnosticsDocGenerator")
    args(diagnosticsDocsFile.asFile.absolutePath, "--check")
  }

tasks.named("check") { dependsOn(checkDiagnosticsDocs) }

wire {
  kotlin { javaInterop = false }
  sourcePath("src/main/proto")
}

kotlin.sourceSets {
  commonMain {
    dependencies {
      implementation(project(":metro-common"))
      implementation(libs.metro.runtime)
      implementation(libs.androidx.collection)
      implementation(libs.androidx.tracing.wire)
      implementation(libs.picnic)
      implementation(libs.mordant.core)
      implementation(libs.wire.runtime)
      implementation(libs.kotlinx.serialization.json)
      implementation(project(":compiler-compat"))
    }
  }

  commonTest {
    dependencies {
      implementation(libs.kotlin.reflect)
      // Cover for https://github.com/tschuchortdev/kotlin-compile-testing/issues/274
      implementation(libs.kotlin.aptEmbeddable)
      implementation(libs.kct)
      implementation(libs.kct.ksp)
      implementation(libs.okio)
      implementation(libs.junit)
      implementation(libs.kotlin.test)
      implementation(libs.truth)
      implementation(libs.coroutines)
      implementation(libs.coroutines.test)
      implementation(libs.dagger.compiler)
      implementation(libs.dagger.runtime)
      implementation(libs.androidx.collection)
    }
  }

  entryPoint {
    dependencies {
      compileOnly(libs.poko.annotations) // Otherwise Poko fails
    }
  }
}

configurations.all {
  exclude(group = "org.jetbrains.kotlin", module = "kotlin-test-junit5")
}
