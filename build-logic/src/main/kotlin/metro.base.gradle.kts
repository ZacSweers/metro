// Copyright (C) 2025 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
import com.vanniktech.maven.publish.DeploymentValidation
import com.vanniktech.maven.publish.MavenPublishBaseExtension
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.compile.JavaCompile
import org.gradle.jvm.toolchain.JavaLanguageVersion
import org.gradle.jvm.toolchain.JavaToolchainService
import org.gradle.kotlin.dsl.withType
import org.gradle.process.CommandLineArgumentProvider
import org.jetbrains.dokka.gradle.DokkaExtension
import org.jetbrains.dokka.gradle.engine.parameters.VisibilityModifier
import org.jetbrains.kotlin.gradle.dsl.JvmDefaultMode
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinBaseExtension
import org.jetbrains.kotlin.gradle.dsl.KotlinJvmCompilerOptions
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

val jdkVersion = catalogVersion("jdk")
val jvmTargetVersion = catalogVersion("jvmTarget")
val compilerJvmTargetVersion = catalogVersion("compilerJvmTarget")

// Runtime builds with the lower target runtime version.
val isRuntime = rootProject.name == "runtime"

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

val bcutil = metroCatalog.findLibrary("bcutil").get()

configurations.configureEach {
  resolutionStrategy {
    failOnDynamicVersions()

    // The range from bcpkix makes Gradle query every repository for metadata.
    force(bcutil)
  }
}

pluginManager.withPlugin("org.jetbrains.intellij.platform") {
  configurations.configureEach {
    withDependencies {
      for (dependency in withType<ExternalModuleDependency>()) {
        if (!dependency.group.startsWith("com.jetbrains.intellij.")) {
          continue
        }

        // The IntelliJ plugin prefers the target IDE build but allows older builds on its branch.
        val preferredVersion = dependency.versionConstraint.preferredVersion
        if (preferredVersion.isNotEmpty()) {
          dependency.version { strictly(preferredVersion) }
        }
      }
    }
  }
}

// Java configuration
pluginManager.withPlugin("java") {
  extensions.configure<JavaPluginExtension> {
    toolchain { languageVersion.convention(JavaLanguageVersion.of(jdkVersion)) }
  }
  tasks.withType<JavaCompile>().configureEach {
    options.release.convention(metroExtension.jvmTarget.map(String::toInt))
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
plugins.withType<KotlinBasePlugin> {
  tasks.withType<KotlinCompilationTask<*>>().configureEach {
    compilerOptions {
      progressiveMode.convention(metroExtension.progressiveMode)
      languageVersion.convention(metroExtension.languageVersion)
      apiVersion.convention(metroExtension.apiVersion)
      if (!isRuntime) {
        freeCompilerArgs.add("-Xname-based-destructuring=complete")
      }

      if (isSamplesBuild) {
        if (kotlinLanguageVersionOverride.isPresent) {
          languageVersion.set(kotlinLanguageVersionOverride)
        }
        if (kotlinApiVersionOverride.isPresent) {
          apiVersion.set(kotlinApiVersionOverride)
        }
        freeCompilerArgs.addAll(kotlinAdditionalCliOptions)
      }
      if (this is KotlinJvmCompilerOptions) {
        jvmTarget.convention(metroExtension.jvmTarget.map(JvmTarget::fromTarget))
        jvmDefault.convention(JvmDefaultMode.NO_COMPATIBILITY)
        freeCompilerArgs.add("-Xassertions=jvm")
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
    }
  }
}

pluginManager.withPlugin("org.jetbrains.kotlin.multiplatform") {
  // An unpublished helper like race-test has no Android consumers. It sets this in its own
  // gradle.properties to skip the target. providers.gradleProperty() doesn't read a subproject's
  // gradle.properties, so this looks the property up on the project.
  val skipsAndroidTarget = findProperty("metro.kmp.skipAndroid")?.toString().toBoolean()
  if (isRuntime && !skipsAndroidTarget) {
    apply(plugin = "com.android.kotlin.multiplatform.library")
  }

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
    val publishedKotlin = catalogVersion("kotlinPublished")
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
for (plugin in listOf("application", "library", "kotlin.multiplatform.library", "test")) {
  pluginManager.withPlugin("com.android.$plugin") { apply(plugin = "metro.android") }
}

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
