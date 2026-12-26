// Copyright (C) 2024 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
import com.github.jengelman.gradle.plugins.shadow.tasks.ShadowJar
import dev.drewhamilton.poko.gradle.PokoFirIdeMode
import dev.zacsweers.metro.gradle.RequiresIdeSupport
import org.jetbrains.kotlin.tooling.core.KotlinToolingVersion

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
  alias(libs.plugins.kotlin.jvm)
  alias(libs.plugins.kotlin.plugin.serialization)
  alias(libs.plugins.poko)
  alias(libs.plugins.buildConfig)
  alias(libs.plugins.wire)
  alias(libs.plugins.shadow) apply false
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
  // We embed and shade the runtime in the compiler's shadow JAR
  automaticallyAddRuntimeDependencies.set(false)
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
    buildConfigField(
      "String",
      "METRO_VERSION",
      providers.gradleProperty("VERSION_NAME").map { "\"$it\"" },
    )
    buildConfigField("String", "PLUGIN_ID", libs.versions.pluginId.map { "\"$it\"" })
    // Metadata version written into Metro's custom metadata.
    buildConfigField("Int", "METADATA_VERSION", 1)

    // Same source as the Gradle plugin's supported-version list.
    val versionAliasesFile =
      rootProject.isolated.projectDirectory.dir("compiler-compat").file("version-aliases.txt")
    val supportedVersions =
      versionAliasesFile.asFile
        .readLines()
        .filterNot { it.isBlank() || it.startsWith('#') }
        .map { KotlinToolingVersion(it) }
        .sorted()
    buildConfigField(
      "List<String>",
      "SUPPORTED_KOTLIN_VERSIONS",
      "listOf(${supportedVersions.joinToString { "\"$it\"" }})",
    )
  }
  sourceSets.named("test") {
    buildConfigField("String", "JVM_TARGET", libs.versions.jvmTarget.map { "\"$it\"" })
  }
}

val requestedTestCompilerVersion =
  providers
    .gradleProperty("metro.testCompilerVersion")
    .orElse(providers.gradleProperty("kotlin_version"))
    .orElse(libs.versions.kotlin)
    .get()
// kotlin-compile-testing 0.14.0 still calls CommonToolArguments.getErrors().
// The compiler-tests module exercises the requested compiler directly.
val testCompilerVersion =
  if (
    KotlinToolingVersion(requestedTestCompilerVersion) >= KotlinToolingVersion("2.5.20-dev-8861")
  ) {
    libs.versions.kotlin.get()
  } else {
    requestedTestCompilerVersion
  }

val compilerFixtureClasspath =
  configurations.create("compilerFixtureClasspath") {
    attributes { attribute(Usage.USAGE_ATTRIBUTE, objects.named(Usage.JAVA_RUNTIME)) }
    resolutionStrategy.force("org.jetbrains.kotlin:kotlin-stdlib:$testCompilerVersion")
  }

tasks.test {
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
}

val generateDiagnosticsDocs =
  tasks.register<JavaExec>("generateDiagnosticsDocs") {
    group = "documentation"
    description = "Generates docs/diagnostics.md from the MetroErrorCode registry."
    classpath = sourceSets.main.get().runtimeClasspath + diagnosticsDocsRuntime
    mainClass.set("dev.zacsweers.metro.compiler.diagnostics.DiagnosticsDocGenerator")
    args(diagnosticsDocsFile.asFile.absolutePath)
  }

val checkDiagnosticsDocs =
  tasks.register<JavaExec>("checkDiagnosticsDocs") {
    group = "verification"
    description = "Verifies docs/diagnostics.md is up to date with the MetroErrorCode registry."
    classpath = sourceSets.main.get().runtimeClasspath + diagnosticsDocsRuntime
    mainClass.set("dev.zacsweers.metro.compiler.diagnostics.DiagnosticsDocGenerator")
    args(diagnosticsDocsFile.asFile.absolutePath, "--check")
  }

tasks.named("check") { dependsOn(checkDiagnosticsDocs) }

wire { kotlin { javaInterop = false } }

/**
 * Kotlin native requires the compiler plugin to embed its dependencies. (See
 * https://youtrack.jetbrains.com/issue/KT-53477)
 *
 * In order to do this, we replace the default jar task with a shadowJar task that embeds the
 * dependencies from the "embedded" configuration.
 */
val embedded = configurations.dependencyScope("embedded")

val embeddedClasspath = configurations.resolvable("embeddedClasspath") { extendsFrom(embedded) }

val shadowR8 =
  configurations.register("shadowR8") {
    isCanBeConsumed = false
    isCanBeResolved = false
  }

val r8Libraries = configurations.dependencyScope("r8Libraries")

val r8LibraryClasspath =
  configurations.resolvable("r8LibraryClasspath") { extendsFrom(r8Libraries) }

configurations.named("compileOnly").configure { extendsFrom(embedded) }

configurations.named("testImplementation").configure { extendsFrom(embedded) }

tasks.jar.configure { enabled = false }

val shadowJar =
  tasks.register("shadowJar", ShadowJar::class.java) {
    from(java.sourceSets.main.map { it.output })
    // The published compiler only needs the main source set's classes.
    sourceSetsClassesDirs.setFrom(java.sourceSets.main.map { it.output.classesDirs })
    configurations.add(embeddedClasspath)

    minimize {
      exclude(dependency("dev.zacsweers.metro:compiler-compat.*:.*"))
      exclude(dependency("dev.zacsweers.metro:metro-common:.*"))
      r8 {
        // Compat implementations receive callbacks from Kotlin compiler classes on the library
        // classpath, so R8 cannot discover these usages itself.
        keepRules.add(
          """
          -keep class dev.zacsweers.metro.compiler.compat.** { *; }
          -keepattributes AnnotationDefault,EnclosingMethod,Exceptions,InnerClasses,RuntimeInvisibleAnnotations,RuntimeVisibleAnnotations,Signature
          -dontwarn com.intellij.**
          -dontwarn org.intellij.**
          -dontwarn org.jetbrains.**
          """
            .trimIndent(),
        )
        args.add("--no-minification")
        // Extracted dependency rules and relocated signatures emit expected info diagnostics.
        args.addAll(listOf("--map-diagnostics", "info", "none"))
        args.addAll(
          providers.provider {
            r8LibraryClasspath
              .get()
              .files
              .sortedBy { it.name }
              .flatMap {
                listOf("--lib", it.absolutePath)
              }
          },
        )
      }
    }

    // TODO these are relocated, do we need to/can we exclude these?
    //  exclude("META-INF/wire-runtime.kotlin_module")
    //  exclude("META-INF/okio.kotlin_module")
    dependencies {
      exclude(dependency("org.jetbrains:.*"))
      exclude(dependency("org.intellij:.*"))
      exclude(dependency("org.jetbrains.kotlin:.*"))
      exclude(dependency("dev.drewhamilton.poko:.*"))
    }

    duplicatesStrategy = DuplicatesStrategy.INCLUDE
    mergeServiceFiles()

    // Multiple embedded deps ship a JPMS `module-info.class` (incl. multi-release variants under
    // META-INF/versions/N/). They describe the unshaded namespace, so they're meaningless after
    // relocation.
    exclude("module-info.class")
    exclude("META-INF/versions/*/module-info.class")

    relocate("androidx.collection", "dev.zacsweers.metro.compiler.shaded.androidx.collection")
    relocate("androidx.tracing", "dev.zacsweers.metro.compiler.shaded.androidx.tracing")
    relocate("com.squareup.wire", "dev.zacsweers.metro.compiler.shaded.com.squareup.wire")
    relocate("com.squareup.okio", "dev.zacsweers.metro.compiler.shaded.com.squareup.okio")
    relocate("com.jakewharton.picnic", "dev.zacsweers.metro.compiler.shaded.com.jakewharton.picnic")
    relocate(
      "com.jakewharton.crossword",
      "dev.zacsweers.metro.compiler.shaded.com.jakewharton.crossword",
    )
    relocate(
      "kotlinx.serialization",
      "dev.zacsweers.metro.compiler.shaded.kotlinx.serialization",
    )
    relocate(
      "com.github.ajalt.mordant",
      "dev.zacsweers.metro.compiler.shaded.com.github.ajalt.mordant",
    )
    relocate("okio", "dev.zacsweers.metro.compiler.shaded.okio")
    // Relocate the metro runtime while excluding the compiler's own package
    relocate("dev.zacsweers.metro", "dev.zacsweers.metro.compiler.shaded.metro") {
      exclude("dev.zacsweers.metro.compiler.**")
      // Metro's annotation lookup still uses string-built runtime package names. Relocate classes,
      // but keep those string constants pointed at the public runtime package so the shaded
      // compiler
      // can run without an unshaded metro-common copy on the same classpath.
      skipStringConstants = true
    }
  }

/**
 * The wire and poko plugin add their dependencies automatically. This is not needed because we can
 * either ignore or embed them so we remove them.
 *
 * Note: this is done in `afterEvaluate` to run after wire:
 * https://github.com/square/wire/blob/34931324f09c5827a624c056e1040dc8d01cbcd9/wire-gradle-plugin/src/main/kotlin/com/squareup/wire/gradle/WirePlugin.kt#L75
 *
 * Same for poko:
 * https://github.com/drewhamilton/Poko/blob/7bde5b23cc65a95a894e0ba0fb305704c49382f0/poko-gradle-plugin/src/main/kotlin/dev/drewhamilton/poko/gradle/PokoGradlePlugin.kt#L19
 */
project.afterEvaluate {
  configurations.named("api") {
    dependencies.removeIf { it is ExternalDependency && it.group == "com.squareup.wire" }
  }
  configurations.named("implementation") {
    dependencies.removeIf { it is ExternalDependency && it.group == "dev.drewhamilton.poko" }
  }
}

for (c in arrayOf("apiElements", "runtimeElements")) {
  configurations.named(c) { artifacts.removeIf { true } }
  artifacts.add(c, shadowJar)
}

dependencies {
  add(shadowR8.name, libs.r8)
  add(r8Libraries.name, libs.kotlin.stdlib)

  compileOnly(libs.kotlin.compiler)
  compileOnly(libs.kotlin.stdlib)
  compileOnly(libs.poko.annotations)
  compileOnly(libs.androidx.collection)

  add(embedded.name, project(":metro-common"))
  add(embedded.name, libs.metro.runtime)
  add(embedded.name, libs.androidx.collection)
  add(embedded.name, libs.androidx.tracing.wire)
  add(embedded.name, libs.picnic)
  add(embedded.name, libs.mordant.core)
  add(embedded.name, libs.wire.runtime)
  add(embedded.name, libs.kotlinx.serialization.json)
  add(embedded.name, project(":compiler-compat"))
  rootProject.isolated.projectDirectory.dir("compiler-compat").asFile.listFiles()!!.forEach {
    if (it.isDirectory && it.name.startsWith("k") && File(it, "version.txt").exists()) {
      add(embedded.name, project(":compiler-compat:${it.name}"))
    }
  }

  testCompileOnly(libs.poko.annotations)

  compilerFixtureClasspath(libs.metro.interop.dagger)
  compilerFixtureClasspath(libs.anvil.annotations)

  testImplementation(libs.kotlin.reflect)
  testImplementation(libs.kotlin.stdlib)
  testRuntimeOnly("org.jetbrains.kotlin:kotlin-compiler:$testCompilerVersion")
  // Cover for https://github.com/tschuchortdev/kotlin-compile-testing/issues/274
  testImplementation(libs.kotlin.aptEmbeddable)
  testImplementation(libs.kct)
  testImplementation(libs.kct.ksp)
  testImplementation(libs.okio)
  testImplementation(libs.junit)
  testImplementation(libs.kotlin.test)
  testImplementation(libs.truth)
  testImplementation(libs.coroutines)
  testImplementation(libs.coroutines.test)
  testImplementation(libs.dagger.compiler)
  testImplementation(libs.dagger.runtime)
  testImplementation(libs.androidx.collection)
}
