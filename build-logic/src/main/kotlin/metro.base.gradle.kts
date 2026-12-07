// Copyright (C) 2025 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
import com.vanniktech.maven.publish.DeploymentValidation
import com.vanniktech.maven.publish.MavenPublishBaseExtension
import org.jetbrains.dokka.gradle.DokkaExtension
import org.jetbrains.dokka.gradle.engine.parameters.VisibilityModifier
import org.jetbrains.kotlin.gradle.dsl.JvmDefaultMode
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinBaseExtension
import org.jetbrains.kotlin.gradle.dsl.KotlinCommonCompilerOptions
import org.jetbrains.kotlin.gradle.dsl.KotlinJvmCompilerOptions
import org.jetbrains.kotlin.gradle.dsl.KotlinJvmProjectExtension
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension
import org.jetbrains.kotlin.gradle.dsl.KotlinVersion
import org.jetbrains.kotlin.gradle.plugin.KotlinBasePlugin
import org.jetbrains.kotlin.gradle.targets.js.testing.KotlinJsTest
import org.jetbrains.kotlin.gradle.tasks.KotlinCompilationTask

abstract class UnsafeMemoryAccessArgumentProvider : CommandLineArgumentProvider {
  @get:Input abstract val javaVersion: Property<Int>

  override fun asArguments(): Iterable<String> =
    if (javaVersion.get() >= 23) {
      listOf("--sun-misc-unsafe-memory-access=allow")
    } else {
      emptyList()
    }
}

val catalog = rootProject.extensions.getByType<VersionCatalogsExtension>().named("libs")
val jdkVersion = catalog.findVersion("jdk").get().requiredVersion
val jvmTargetVersion = catalog.findVersion("jvmTarget").get().requiredVersion
val compilerJvmTargetVersion = catalog.findVersion("compilerJvmTarget").get().requiredVersion
val isSamplesBuild = rootProject.name == "metro-samples"
val kotlinLanguageVersionOverride =
  providers.gradleProperty("kotlin_language_version").map(KotlinVersion::fromVersion)
val kotlinApiVersionOverride =
  providers.gradleProperty("kotlin_api_version").map(KotlinVersion::fromVersion)
val kotlinAdditionalCliOptions =
  providers
    .gradleProperty("kotlin_additional_cli_options")
    .map { value -> value.trim().split(Regex("\\s+")).filter(String::isNotEmpty) }
    .orElse(emptyList())

val metroExtension =
  project.extensions.create<MetroProjectExtension>("metroProject").apply {
    jvmTarget.convention(
      if (isCompilerProject) {
        compilerJvmTargetVersion
      } else {
        jvmTargetVersion
      },
    )
  }

// Java configuration
pluginManager.withPlugin("java") {
  extensions.configure<JavaPluginExtension> {
    toolchain { languageVersion.convention(JavaLanguageVersion.of(jdkVersion)) }
  }
}

pluginManager.withPlugin("java-base") {
  tasks.withType<JavaCompile>().configureEach {
    // AGP manages its own Java compiles and rejects --release because it sets up the bootclasspath
    // itself (see issuetracker.google.com/278800528).
    val isAndroidProject = pluginManager.hasPlugin("com.android.base")
    if (!isAndroidProject) {
      options.release.convention(metroExtension.jvmTarget.map(String::toInt))
    }
  }
}

// Suppress native access warnings and ReservedStackAccess warnings in forked JVMs
val ciVerbose = providers.gradleProperty("metro.ciVerbose").map { it.toBoolean() }.orElse(false)
val configuredTestJavaVersion = providers.gradleProperty("metro.testJavaVersion").map(String::toInt)
val effectiveTestJavaVersion = configuredTestJavaVersion.orElse(jdkVersion.toInt())

pluginManager.withPlugin("java-base") {
  if (configuredTestJavaVersion.isPresent) {
    val javaToolchains = extensions.getByType<JavaToolchainService>()
    tasks.withType<Test>().configureEach {
      javaLauncher.set(
        javaToolchains.launcherFor {
          languageVersion.set(configuredTestJavaVersion.map(JavaLanguageVersion::of))
        },
      )
    }
  }
}

tasks.withType<Test>().configureEach {
  jvmArgs("--enable-native-access=ALL-UNNAMED")
  if (effectiveTestJavaVersion.get() >= 23) {
    jvmArgs("--sun-misc-unsafe-memory-access=allow")
  }
  jvmArgs("-XX:StackReservedPages=0")

  // metro.ciVerbose surfaces test-lifecycle events (started/passed/skipped/failed) and stdout/err
  // so CI logs show in-flight test progress instead of just batch-completion summaries. Useful
  // for diagnosing test hangs where the build dies inside a single test without ever printing a
  // result line.
  if (ciVerbose.get()) {
    testLogging {
      events("started", "passed", "skipped", "failed")
      showStandardStreams = true
      showStackTraces = true
      showCauses = true
      exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
      displayGranularity = 0
    }
  }
}

tasks.withType<JavaExec>().configureEach {
  jvmArgs(
    "--enable-native-access=ALL-UNNAMED",
    "-XX:StackReservedPages=0",
  )

  val launcherJavaVersion = javaLauncher.map { it.metadata.languageVersion.asInt() }
  jvmArgumentProviders.add(
    objects.newInstance<UnsafeMemoryAccessArgumentProvider>().apply {
      javaVersion.set(launcherJavaVersion)
    },
  )
}

// Kotlin configuration
private fun KotlinCommonCompilerOptions.configure() {
  progressiveMode.convention(metroExtension.progressiveMode)
  languageVersion.convention(metroExtension.languageVersion)
  apiVersion.convention(metroExtension.apiVersion)
  if (isSamplesBuild) {
    if (kotlinLanguageVersionOverride.isPresent) {
      languageVersion.set(kotlinLanguageVersionOverride)
    }
    if (kotlinApiVersionOverride.isPresent) {
      apiVersion.set(kotlinApiVersionOverride)
    }
    freeCompilerArgs.addAll(kotlinAdditionalCliOptions)
  }
  if (isCompilerProject) {
    freeCompilerArgs.addAll(
      "-Xreturn-value-checker=full",
      "-Xcontext-sensitive-resolution",
      "-Xwhen-expressions=indy",
      //  "-Xallow-contracts-on-more-functions",
      //  "-Xallow-condition-implies-returns-contracts",
      //  "-Xallow-holdsin-contract",
    )
    optIn.addAll(
      "kotlin.contracts.ExperimentalContracts",
      "kotlin.contracts.ExperimentalExtendedContracts",
      "org.jetbrains.kotlin.compiler.plugin.ExperimentalCompilerApi",
      "org.jetbrains.kotlin.ir.symbols.UnsafeDuringIrConstructionAPI",
    )
  }
}

plugins.withType<KotlinBasePlugin> {
  extensions.findByType<KotlinMultiplatformExtension>()?.compilerOptions { configure() }
  extensions.findByType<KotlinJvmProjectExtension>()?.compilerOptions { configure() }
  tasks.withType<KotlinCompilationTask<*>>().configureEach {
    compilerOptions {
      if (this is KotlinJvmCompilerOptions) {
        jvmTarget.convention(metroExtension.jvmTarget.map(JvmTarget::fromTarget))
        jvmDefault.convention(JvmDefaultMode.NO_COMPATIBILITY)
        freeCompilerArgs.add("-Xassertions=jvm")
      }
    }
  }
}

pluginManager.withPlugin("org.jetbrains.kotlin.multiplatform") {
  // Suppress "WASI is an experimental feature" Node.js warnings
  tasks.withType<KotlinJsTest>().configureEach {
    if (name.contains("wasmWasi", ignoreCase = true)) {
      nodeJsArgs += "--no-warnings"
    }
  }
}

pluginManager.withPlugin("metro.publish") {
  val metroArtifact = extensions.getByType<MetroArtifactExtension>()
  tasks.withType<KotlinCompilationTask<*>>().configureEach {
    compilerOptions {
      if (this is KotlinJvmCompilerOptions) {
        // Configuration required to produce unique META-INF/*.kotlin_module file names
        moduleName.set(metroArtifact.artifactId)
      }
    }
  }

  val isNotCompiler = project.path != ":compiler" && !project.path.startsWith(":compiler-compat")

  if (isNotCompiler) {
    val publishedKotlin = catalog.findVersion("kotlinPublished").get().requiredVersion
    plugins.withType<KotlinBasePlugin> {
      extensions.configure<KotlinBaseExtension> { coreLibrariesVersion = publishedKotlin }
    }

    val metroRuntimeLanguageVersion = publishedKotlin.take(3)
    val runtimeKotlinVersion = KotlinVersion.fromVersion(metroRuntimeLanguageVersion)
    metroExtension.languageVersion.convention(runtimeKotlinVersion)
    metroExtension.apiVersion.convention(runtimeKotlinVersion)
    if (runtimeKotlinVersion < KotlinVersion.DEFAULT) {
      metroExtension.progressiveMode.set(false)
    }
  }

  // Maven publish configuration
  plugins.withId("com.vanniktech.maven.publish") {
    // Apply dokka for non-compiler projects
    if (isNotCompiler) {
      apply(plugin = "org.jetbrains.dokka")
    }

    extensions.configure<MavenPublishBaseExtension> {
      publishToMavenCentral(
        automaticRelease = true,
        validateDeployment = DeploymentValidation.VALIDATED,
      )
    }
  }
}

// Android configuration
pluginManager.withPlugin("com.android.library") { apply(plugin = "metro.android") }

pluginManager.withPlugin("com.android.application") { apply(plugin = "metro.android") }

// Dokka configuration
pluginManager.withPlugin("org.jetbrains.dokka") {
  extensions.configure<DokkaExtension> {
    basePublicationsDirectory.convention(layout.buildDirectory.dir("dokkaDir"))
    dokkaSourceSets.configureEach {
      skipDeprecated.convention(true)
      documentedVisibilities.add(VisibilityModifier.Public)
      reportUndocumented.convention(true)
      perPackageOption {
        matchingRegex.set(".*\\.internal.*")
        suppress.set(true)
      }
      sourceLink {
        localDirectory.convention(layout.projectDirectory.dir("src"))
        val repositoryDir =
          if (rootProject.name == "runtime") {
            rootProject.projectDir.parentFile
          } else {
            rootProject.projectDir
          }
        val relPath = projectDir.relativeTo(repositoryDir).invariantSeparatorsPath
        remoteUrl(
          providers.gradleProperty("POM_SCM_URL").map { scmUrl ->
            "${scmUrl.trimEnd('/')}/tree/main/$relPath"
          },
        )
        remoteLineSuffix.convention("#L")
      }
    }
  }
}

plugins.withId("com.autonomousapps.testkit") {
  rootProject.tasks.named("installForFunctionalTest") {
    dependsOn(tasks.named("installForFunctionalTest"))
  }
}
