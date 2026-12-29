// Copyright (C) 2024 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
import com.android.build.gradle.internal.lint.AndroidLintAnalysisTask
import com.android.build.gradle.internal.lint.LintModelWriterTask
import com.github.jengelman.gradle.plugins.shadow.tasks.ShadowJar
import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.KotlinVersion
import org.jetbrains.kotlin.tooling.core.KotlinToolingVersion

plugins {
  alias(libs.plugins.kotlin.jvm)
  alias(libs.plugins.kotlin.plugin.serialization)
  `java-gradle-plugin`
  alias(libs.plugins.buildConfig)
  alias(libs.plugins.android.lint)
  alias(libs.plugins.shadow) apply false
  id("metro.base")
  id("metro.publish")
}

metroArtifact {
  artifactId.set("gradle-plugin")
  name.set("Metro Gradle Plugin")
}

metroProject {
  jvmTarget.set(libs.versions.compilerJvmTarget)
  // Lower version for Gradle compat
  // https://docs.gradle.org/current/userguide/compatibility.html#kotlin
  languageVersion.set(KotlinVersion.KOTLIN_2_2)
  apiVersion.set(KotlinVersion.KOTLIN_2_2)
}

// Gradle continues to have the most obvious APIs
listOf("runtimeElements", "apiElements").forEach { configurationName ->
  configurations.named(configurationName).configure {
    attributes {
      attribute(GradlePluginApiVersion.GRADLE_PLUGIN_API_VERSION_ATTRIBUTE, objects.named("8.8"))
    }
  }
}

tasks.withType<ValidatePlugins>().configureEach { enableStricterValidation = true }

buildConfig {
  packageName("dev.zacsweers.metro.gradle")
  useKotlinOutput {
    topLevelConstants = true
    internalVisibility = true
  }
  buildConfigField("String", "VERSION", providers.gradleProperty("VERSION_NAME").map { "\"$it\"" })
  buildConfigField("String", "PLUGIN_ID", libs.versions.pluginId.map { "\"$it\"" })

  // Collect all supported Kotlin versions from compiler-compat modules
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

gradlePlugin {
  this.plugins {
    register("metroPlugin") {
      id = "dev.zacsweers.metro"
      implementationClass = "dev.zacsweers.metro.gradle.MetroGradleSubplugin"
    }
  }
}

tasks.processResources {
  from(rootProject.isolated.projectDirectory.file("design/pluginIcon_dark.svg")) {
    into("dev/zacsweers/metro/gradle/analysis")
  }
}

kotlin.compilerOptions.optIn.addAll(
  "dev.zacsweers.metro.graph.ExperimentalMetroGraphApi",
  "dev.zacsweers.metro.gradle.DelicateMetroGradleApi",
  "kotlinx.serialization.ExperimentalSerializationApi",
)

tasks.compileTestKotlin {
  compilerOptions.optIn.add("dev.zacsweers.metro.gradle.ExperimentalMetroGradleApi")
}

/**
 * We shade guava, graph-support, ASM, and KotlinPoet to avoid conflicts with other Gradle plugins
 * that may use different versions.
 *
 * The shadow jar leaves out Kotlin artifacts because Gradle supplies the Kotlin runtime. That
 * includes KotlinPoet's kotlin-reflect dependency. The plugin only builds KotlinPoet names from
 * strings, so it doesn't call into kotlin-reflect.
 */
val embedded = configurations.dependencyScope("embedded")

val embeddedClasspath = configurations.resolvable("embeddedClasspath") { extendsFrom(embedded) }

configurations.named("compileOnly").configure { extendsFrom(embedded) }

configurations.named("testImplementation").configure { extendsFrom(embedded) }

configurations.named("functionalTestImplementation").configure { extendsFrom(embedded) }

tasks.jar.configure { enabled = false }

val shadowJar =
  tasks.register<ShadowJar>("shadowJar") {
    from(java.sourceSets.main.map { it.output })
    configurations.add(embeddedClasspath)

    dependencies {
      exclude(dependency("org.jetbrains:.*"))
      exclude(dependency("org.intellij:.*"))
      exclude(dependency("org.jetbrains.kotlin:.*"))
    }

    duplicatesStrategy = DuplicatesStrategy.INCLUDE
    mergeServiceFiles()

    relocate("com.google.common", "dev.zacsweers.metro.gradle.shaded.com.google.common")
    relocate("com.google.thirdparty", "dev.zacsweers.metro.gradle.shaded.com.google.thirdparty")
    relocate("com.google.errorprone", "dev.zacsweers.metro.gradle.shaded.com.google.errorprone")
    relocate("com.google.j2objc", "dev.zacsweers.metro.gradle.shaded.com.google.j2objc")
    relocate("com.autonomousapps", "dev.zacsweers.metro.gradle.shaded.com.autonomousapps")
    relocate("org.objectweb.asm", "dev.zacsweers.metro.gradle.shaded.org.objectweb.asm")
    relocate("com.squareup.kotlinpoet", "dev.zacsweers.metro.gradle.shaded.com.squareup.kotlinpoet")
  }

for (c in arrayOf("apiElements", "runtimeElements")) {
  configurations.named(c) { artifacts.removeIf { true } }
  artifacts.add(c, shadowJar)
}

tasks.withType<AndroidLintAnalysisTask>().configureEach { dependsOn(shadowJar) }

tasks.withType<LintModelWriterTask>().configureEach { dependsOn(shadowJar) }

dependencies {
  api(project(":graphs"))
  implementation(project(":graph-viewer"))
  compileOnly(libs.kotlin.gradlePlugin)
  compileOnly(libs.kotlin.gradlePlugin.api)
  compileOnly(libs.kotlin.stdlib)
  implementation(project(":metro-common"))
  implementation(libs.kotlinx.serialization.json)
  implementation(libs.okio)

  add(embedded.name, libs.graphSupport)
  add(embedded.name, libs.guava)
  add(embedded.name, libs.asm)
  add(embedded.name, libs.kotlinpoet)

  lintChecks(libs.androidx.lint.gradle)

  testImplementation(libs.assertk)
  testImplementation(libs.junit)
  testImplementation(libs.truth)
  testImplementation(libs.kotlin.stdlib)
  testImplementation(libs.kotlin.test)
  testImplementation(libs.okioFakeFileSystem)

  functionalTestImplementation(libs.junit)
  functionalTestImplementation(libs.truth)
  functionalTestImplementation(libs.kotlin.stdlib)
  functionalTestImplementation(libs.kotlin.test)
  functionalTestImplementation(libs.kotlinx.serialization.json)
  functionalTestImplementation(project(":metro-common"))
  functionalTestImplementation(libs.testkit.support)
  functionalTestImplementation(libs.testkit.truth)
  functionalTestRuntimeOnly(libs.metro.runtime)
  functionalTestRuntimeOnly(libs.metro.runtimeCoroutines)
  functionalTestRuntimeOnly(libs.metro.interop.dagger)
  functionalTestRuntimeOnly(libs.circuit.runtime.presenter)
  functionalTestRuntimeOnly(libs.circuit.serialization)
}

val testCompilerVersion =
  providers
    .gradleProperty("metro.testCompilerVersion")
    .orElse(providers.gradleProperty("kotlin_version"))
    .orElse(libs.versions.kotlin)
    .get()
val testCompilerRepositoryUrl = providers.gradleProperty("kotlin_repo_url").orNull

fun androidHomeOrNull(): File? {
  val localProps = rootProject.isolated.projectDirectory.file("local.properties").asFile
  if (localProps.exists()) {
    val properties = Properties()
    localProps.inputStream().use { properties.load(it) }
    val sdkHome = properties.getProperty("sdk.dir")?.let(::File)
    if (sdkHome?.exists() == true) return sdkHome
  }
  val androidHome = System.getenv("ANDROID_HOME")?.let(::File)
  return if (androidHome?.exists() == true) androidHome else null
}

// Forwarded to KmpTarget.selectedTargets() to scope IC test parameterization. PR/branch CI leaves
// this unset (JVM only); main runs use a per-target value or `all` to fan out across targets.
val functionalTestKmpTarget = providers.gradleProperty("metro.functionalTestKmpTarget").orNull
val testOmitRedundantMirrors = providers.gradleProperty("metro.testOmitRedundantMirrors").orNull

// Mac CI keeps Native linking on one worker and runs the remaining tests separately.
val functionalTestMacosPartition =
  providers
    .gradleProperty("metro.functionalTestMacosPartition")
    .map { value ->
      require(value == "native" || value == "portable") {
        "metro.functionalTestMacosPartition must be native or portable: $value"
      }
      value
    }
    .orNull

// CI configures functional test workers and fixture caching separately.
val functionalTestMaxParallelForks =
  providers
    .gradleProperty("metro.functionalTestMaxParallelForks")
    .map { value ->
      val forks = value.toIntOrNull()
      require(forks != null && forks > 0) {
        "metro.functionalTestMaxParallelForks must be a positive integer: $value"
      }
      forks
    }
    .orElse(Runtime.getRuntime().availableProcessors() * 2)
// An unset value preserves the generated fixture's existing configuration-cache mode.
val testkitConfigurationCache =
  providers.gradleProperty("metro.testkitConfigurationCache").map(String::toBooleanStrict)
val testkitConfigurationCacheReadOnly =
  providers
    .gradleProperty("metro.testkitConfigurationCacheReadOnly")
    .map(String::toBooleanStrict)
    .orElse(true)

tasks.withType<Test>().configureEach {
  maxParallelForks = Runtime.getRuntime().availableProcessors() * 2
  systemProperty(
    "com.autonomousapps.plugin-under-test.version",
    providers.gradleProperty("VERSION_NAME").get(),
  )
  systemProperty("dev.zacsweers.metro.gradle.test.kotlin-version", testCompilerVersion)
  testCompilerRepositoryUrl?.let {
    systemProperty("dev.zacsweers.metro.gradle.test.kotlin-repo-url", it)
  }
  systemProperty("metro.agpVersion", libs.versions.agp.get())
  systemProperty("metro.androidCompileSdk", libs.versions.android.compileSdk.get())
  systemProperty("metro.serializationVersion", libs.versions.kotlinx.serialization.get())
  systemProperty("metro.circuitVersion", libs.versions.circuit.get())
  systemProperty("metro.buildKotlinVersion", libs.versions.kotlin.get())
  androidHomeOrNull()?.let { systemProperty("metro.androidHome", it.absolutePath) }
  functionalTestKmpTarget?.let { systemProperty("metro.functionalTestKmpTarget", it) }
  testOmitRedundantMirrors?.let { systemProperty("metro.testOmitRedundantMirrors", it) }
}

apply(from = "../gradle/repositories.gradle.kts")

val metroMavenCentralMirrorUrl = extra["metroMavenCentralMirrorUrl"] as String
val metroGradlePluginPortalMirrorUrl = extra["metroGradlePluginPortalMirrorUrl"] as String

tasks.named<Test>("functionalTest") {
  systemProperty("metro.mavenCentralMirrorUrl", metroMavenCentralMirrorUrl)
  systemProperty("metro.gradlePluginPortalMirrorUrl", metroGradlePluginPortalMirrorUrl)

  // The fixtures load the compiler from the repository as a Kotlin compiler plugin.
  dependsOn(
    ":compiler:installForFunctionalTest",
    gradle.includedBuild("runtime").task(":installForFunctionalTest"),
  )

  // The fixtures resolve native and web artifacts outside the test JVM classpath.
  val repository = rootProject.fileTree(rootProject.layout.buildDirectory.dir("functionalTestRepo"))
  if (!project.version.toString().endsWith("-SNAPSHOT", ignoreCase = true)) {
    // Fixed versions resolve by filename. Maven rewrites its indexes with each publication.
    repository.exclude("**/maven-metadata.xml*")
  }

  inputs
    .files(repository)
    .withPropertyName("functionalTestRepository")
    .withPathSensitivity(PathSensitivity.RELATIVE)
  maxParallelForks = functionalTestMaxParallelForks.get()
  val nativePatterns =
    listOf(
      "*[macos*",
      "dev.zacsweers.metro.gradle.extensions.circuit.CircuitNativeTest*",
      "dev.zacsweers.metro.gradle.incremental.NativeICTests*",
    )
  when (functionalTestMacosPartition) {
    "native" -> nativePatterns.forEach { filter.includeTestsMatching(it) }
    "portable" -> nativePatterns.forEach { filter.excludeTestsMatching(it) }
  }
  providers.environmentVariable("METRO_TESTKIT_DIR").orNull?.let {
    systemProperty("org.gradle.testkit.dir", it)
  }
  testkitConfigurationCache.orNull?.let { systemProperty("metro.testkitConfigurationCache", it) }
  systemProperty("metro.testkitConfigurationCacheReadOnly", testkitConfigurationCacheReadOnly.get())
}

tasks
  .named { it == "publishTestKitSupportForJavaPublicationToFunctionalTestRepository" }
  .configureEach { mustRunAfter("signPluginMavenPublication") }
