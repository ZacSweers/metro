// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0

package dev.zacsweers.metro.gradle

import com.autonomousapps.kit.GradleBuilder.build
import com.autonomousapps.kit.GradleBuilder.buildAndFail
import com.autonomousapps.kit.GradleProject
import com.autonomousapps.kit.GradleProject.DslKind
import com.autonomousapps.kit.gradle.Plugin
import com.autonomousapps.kit.gradle.Repository
import com.google.common.truth.Truth.assertThat
import java.io.File
import org.gradle.testkit.runner.TaskOutcome
import org.junit.Test

/**
 * Tests that a normal third-party compiler plugin can extend Metro through its compiler plugin
 * extension API.
 *
 * The fixture builds a three-module project. `:sample-extension` is a compiler plugin modeled after
 * kotlin/compiler-plugin-template and built with the Kotlin compiler plugin DevKit: it implements
 * `MetroIrContributionExtension` to contribute a `@BindingContainer` from `:lib` to graphs scoped
 * to `AppScope`. The app module wires the plugin jar into its compilation via KGP's
 * `kotlinCompilerPluginClasspathMain` configuration.
 *
 * The plugin sets its DevKit `classLoaderId` to Metro's plugin id, so the compiler loads it in the
 * same classloader as Metro. Metro discovers the extension through ServiceLoader, the same path
 * third-party plugins take in real builds.
 */
class CompilerPluginExtensionApiTest {

  @Test
  fun `compiler plugin contributes bindings to graphs through the extension api`() {
    val project = SampleCompilerPluginProject(wirePlugin = true).gradleProject

    // The app's main function checks the contributed binding at runtime, so a successful run
    // proves the plugin was loaded and its container was merged into the graph.
    val result = build(project.rootDir, "runMain")

    assertThat(result.task(":runMain")?.outcome).isEqualTo(TaskOutcome.SUCCESS)
  }

  @Test
  fun `graphs miss contributed bindings without the plugin on the compiler classpath`() {
    val project = SampleCompilerPluginProject(wirePlugin = false).gradleProject

    val result = buildAndFail(project.rootDir, ":compileKotlin", "--console=plain")

    assertThat(result.task(":compileKotlin")?.outcome).isEqualTo(TaskOutcome.FAILED)
    assertThat(result.output).contains("[Metro/MissingBinding]")
  }

  private class SampleCompilerPluginProject(private val wirePlugin: Boolean) :
    MetroProject(multiplatform = false, reportsEnabled = false) {

    override fun buildGradleProject(): GradleProject {
      val appGraph = appGraphSource()
      val externalBindings = externalBindingsSource()
      val registrar = registrarSource()
      val commandLineProcessor = commandLineProcessorSource()
      val contributionExtension = contributionExtensionSource()

      val project =
        newGradleProjectBuilder(DslKind.KOTLIN)
          .withRootProject {
            sources = listOf(appGraph)
            withBuildScript {
              applyMetroDefault()

              // The DevKit applies the multiplatform plugin to :sample-extension. Declaring it
              // here puts a versioned request on the build's classpath, which the subproject
              // then applies without a version.
              plugins.add(
                Plugin(
                  "org.jetbrains.kotlin.multiplatform",
                  getTestCompilerVersion(),
                  apply = false,
                ),
              )

              withKotlin(appBuildScript())
            }
            withMetroSettings()
            // The DevKit builds the sample plugin from locally published snapshots.
            withSettingsScript {
              withPluginRepositories(Repository.MAVEN_LOCAL)
              withDependencyRepositories(Repository.MAVEN_LOCAL)
            }
          }
          .withSubproject("lib") {
            sources += externalBindings
            withBuildScript { applyMetroDefault() }
          }
          .withSubproject("sample-extension") {
            sources += listOf(registrar, commandLineProcessor, contributionExtension)
            withBuildScript {
              plugins(*sampleExtensionPlugins().toTypedArray())
              withKotlin(sampleExtensionBuildScript())
            }
          }
          .write()

      writePluginServiceFile(project.rootDir)
      return project
    }

    private fun appBuildScript(): String = buildString {
      appendLine("dependencies {")
      appendLine("  implementation(project(\":lib\"))")
      if (wirePlugin) {
        appendLine("  add(\"kotlinCompilerPluginClasspathMain\", project(\":sample-extension\"))")
      }
      appendLine("}")
      appendLine()
      appendLine("tasks.register<JavaExec>(\"runMain\") {")
      appendLine("  classpath = sourceSets.main.get().runtimeClasspath")
      appendLine("  mainClass.set(\"test.AppGraphKt\")")
      appendLine("}")
    }

    private fun sampleExtensionPlugins(): List<Plugin> =
      listOf(
        // The root project puts the multiplatform plugin on the classpath, so it applies here
        // without a version.
        Plugin("org.jetbrains.kotlin.multiplatform"),
        Plugin(
          "org.jetbrains.kotlin.compiler.plugin.devkit.compiler-plugin",
          getDevkitVersion(),
        ),
        // The DevKit plugin applies this itself. It only needs to be on the plugin classpath.
        Plugin(
          "org.jetbrains.kotlin.compiler.plugin.devkit.functional-test-publishing",
          getDevkitVersion(),
          apply = false,
        ),
      )

    private fun sampleExtensionBuildScript(): String =
      """
      pluginDevKit {
        pluginId.set("sample.compiler-plugin")

        // The default is the plugin id, whose hyphen is invalid in a package name.
        generatedClassesPackage.set("sample.devkit")

        // Load in the same classloader as Metro so Metro's ServiceLoader can see the extension.
        classLoaderId.set("dev.zacsweers.metro.compiler")

        componentRegistrar.set("sample.SampleCompilerPluginRegistrar")
        commandLineProcessor.set("sample.SampleCommandLineProcessor")
        generateTestsEnabled.set(false)
      }

      kotlin {
        compilerOptions { freeCompilerArgs.add("-Xskip-metadata-version-check") }
        sourceSets {
          commonMain {
            kotlin.setSrcDirs(listOf("src/main/kotlin"))
            resources.setSrcDirs(listOf("src/main/resources"))

            dependencies {
              // Metro provides its own compiler jar at runtime.
              compileOnly("dev.zacsweers.metro:compiler:$PLUGIN_UNDER_TEST_VERSION")
            }
          }
        }
      }
      """
        .trimIndent()

    private fun appGraphSource() =
      source(
        """
        @DependencyGraph(scope = AppScope::class)
        interface AppGraph {
          val message: String
        }

        fun main() {
          val graph = createGraph<AppGraph>()
          check(graph.message == "Hello from a Metro compiler plugin extension!")
        }
        """,
        fileNameWithoutExtension = "AppGraph",
      )

    private fun externalBindingsSource() =
      source(
        // No contribution annotations: only the compiler plugin's extension can associate this
        // container with the app's graph.
        """
        @BindingContainer
        object ExternalBindings {
          @Provides
          fun provideMessage(): String = "Hello from a Metro compiler plugin extension!"
        }
        """,
        fileNameWithoutExtension = "ExternalBindings",
        packageName = "lib",
      )

    private fun registrarSource() =
      source(
        // The registrar is the plugin's DevKit entry point. Metro loads its extensions itself via
        // ServiceLoader, so there is nothing to register here.
        """
        class SampleCompilerPluginRegistrar : DevKitComponentRegistrar {
          override fun CompilerPluginRegistrar.ExtensionStorage.registerExtensions(
            configuration: CompilerConfiguration,
          ) {
          }
        }
        """,
        fileNameWithoutExtension = "SampleCompilerPluginRegistrar",
        packageName = "sample",
        includeDefaultImports = false,
        extraImports =
          arrayOf(
            "org.jetbrains.kotlin.compiler.plugin.CompilerPluginRegistrar",
            "org.jetbrains.kotlin.compiler.plugin.devkit.DevKitComponentRegistrar",
            "org.jetbrains.kotlin.config.CompilerConfiguration",
          ),
      )

    private fun commandLineProcessorSource() =
      source(
        """
        @Suppress("unused") // Used via reflection.
        class SampleCommandLineProcessor : DevKitCLP {
          override val pluginOptions: Collection<AbstractCliOption> = emptyList()

          override fun processOption(
            option: AbstractCliOption,
            value: String,
            configuration: CompilerConfiguration,
          ) {
            error("Unexpected config option: '${'$'}{option.optionName}'")
          }
        }
        """,
        fileNameWithoutExtension = "SampleCommandLineProcessor",
        packageName = "sample",
        includeDefaultImports = false,
        extraImports =
          arrayOf(
            "org.jetbrains.kotlin.compiler.plugin.AbstractCliOption",
            "org.jetbrains.kotlin.compiler.plugin.devkit.DevKitCLP",
            "org.jetbrains.kotlin.config.CompilerConfiguration",
          ),
      )

    private fun contributionExtensionSource() =
      source(
        """
        /**
         * Contributes `lib.ExternalBindings` to graphs scoped to `AppScope`.
         *
         * A real plugin would discover containers and scopes from metadata on the classpath.
         * This sample hardcodes them to keep the fixture focused on the extension wiring.
         */
        class ExternalBindingsContributionExtension(
          private val pluginContext: IrPluginContext,
          private val compatContext: CompatContext,
        ) : MetroIrContributionExtension {

          override fun contributeBindingContainers(
            scope: ClassId,
            callingDeclaration: IrDeclaration,
          ): List<IrClass> {
            if (scope != APP_SCOPE) {
              return emptyList()
            }

            val container = findClass(EXTERNAL_BINDINGS) ?: return emptyList()
            return listOf(container)
          }

          override fun lookupFqNames(scope: ClassId): Collection<FqName> {
            if (scope != APP_SCOPE) {
              return emptyList()
            }

            return listOf(EXTERNAL_BINDINGS.asSingleFqName())
          }

          private fun findClass(classId: ClassId): IrClass? {
            val symbol =
              with(compatContext) {
                pluginContext.finderForBuiltinsCompat().findClass(classId)
              }
            return symbol?.owner
          }

          class Factory : MetroIrContributionExtension.Factory {
            override fun create(
              pluginContext: IrPluginContext,
              compatContext: CompatContext,
              options: MetroOptions,
            ): MetroIrContributionExtension? {
              return ExternalBindingsContributionExtension(pluginContext, compatContext)
            }
          }

          private companion object {
            val APP_SCOPE = ClassId.fromString("dev/zacsweers/metro/AppScope")
            val EXTERNAL_BINDINGS = ClassId.fromString("lib/ExternalBindings")
          }
        }
        """,
        fileNameWithoutExtension = "ExternalBindingsContributionExtension",
        packageName = "sample",
        includeDefaultImports = false,
        extraImports =
          arrayOf(
            "dev.zacsweers.metro.compiler.MetroOptions",
            "dev.zacsweers.metro.compiler.api.ir.MetroIrContributionExtension",
            "dev.zacsweers.metro.compiler.compat.CompatContext",
            "org.jetbrains.kotlin.backend.common.extensions.IrPluginContext",
            "org.jetbrains.kotlin.ir.declarations.IrClass",
            "org.jetbrains.kotlin.ir.declarations.IrDeclaration",
            "org.jetbrains.kotlin.name.ClassId",
            "org.jetbrains.kotlin.name.FqName",
          ),
      )

    private fun writePluginServiceFile(rootDir: File) {
      val servicesDir = rootDir.resolve("sample-extension/src/main/resources/META-INF/services")
      servicesDir.mkdirs()

      // The DevKit generates the standard registrar and processor service files. Metro still
      // discovers extensions via ServiceLoader, so this registration stays manual.
      servicesDir
        .resolve("dev.zacsweers.metro.compiler.api.ir.MetroIrContributionExtension\$Factory")
        .writeText("sample.ExternalBindingsContributionExtension\$Factory")
    }
  }
}
