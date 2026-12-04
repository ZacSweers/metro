// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0

package dev.zacsweers.metro.gradle

import com.autonomousapps.kit.GradleBuilder.build
import com.autonomousapps.kit.GradleBuilder.buildAndFail
import com.autonomousapps.kit.GradleProject
import com.autonomousapps.kit.GradleProject.DslKind
import com.google.common.truth.Truth.assertThat
import java.io.File
import org.gradle.testkit.runner.TaskOutcome
import org.junit.Test

/**
 * Tests that a normal third-party compiler plugin can extend Metro through its compiler plugin
 * extension API.
 *
 * The fixture builds a three-module project. `:sample-extension` is a compiler plugin modeled that
 * implements `MetroIrContributionExtension` to contribute a `@BindingContainer` from `:lib` to
 * graphs scoped to `AppScope`. The root module wires the plugin jar into its compilation via KGP's
 * `kotlinCompilerPluginClasspathMain` configuration.
 */
class CompilerPluginExtensionApiTest {

  @Test
  fun `compiler plugin contributes bindings to graphs through the extension api`() {
    val project = SampleCompilerPluginProject(wirePlugin = true).gradleProject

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
              withKotlin(appBuildScript())
            }
            withMetroSettings()
          }
          .withSubproject("lib") {
            sources += externalBindings
            withBuildScript { applyMetroDefault() }
          }
          .withSubproject("sample-extension") {
            sources += listOf(registrar, commandLineProcessor, contributionExtension)
            withBuildScript {
              plugins(GradlePlugins.Kotlin.jvm())
              withKotlin(sampleExtensionBuildScript())
            }
          }
          .write()

      writePluginServiceFiles(project.rootDir)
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

    private fun sampleExtensionBuildScript(): String =
      """
      kotlin {
        compilerOptions {
          optIn.addAll(
            "org.jetbrains.kotlin.compiler.plugin.ExperimentalCompilerApi",
            "org.jetbrains.kotlin.ir.symbols.UnsafeDuringIrConstructionAPI",
          )
          freeCompilerArgs.add("-Xskip-metadata-version-check")
        }
      }

      dependencies {
        compileOnly("org.jetbrains.kotlin:kotlin-compiler:${getTestCompilerVersion()}")
        compileOnly("dev.zacsweers.metro:compiler:$PLUGIN_UNDER_TEST_VERSION")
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
        packageName = "lib",
      )

    private fun registrarSource() =
      source(
        // The registrar gives the plugin the standard compiler plugin entry point. Metro loads
        // its extensions itself via ServiceLoader, so there is nothing to register here.
        """
        class SampleCompilerPluginRegistrar : CompilerPluginRegistrar() {
          override val pluginId: String = "sample.compiler-plugin"

          override val supportsK2: Boolean = true

          override fun ExtensionStorage.registerExtensions(configuration: CompilerConfiguration) {
          }
        }
        """,
        packageName = "sample",
        includeDefaultImports = false,
        extraImports =
          arrayOf(
            "org.jetbrains.kotlin.compiler.plugin.CompilerPluginRegistrar",
            "org.jetbrains.kotlin.config.CompilerConfiguration",
          ),
      )

    private fun commandLineProcessorSource() =
      source(
        $$"""
        @Suppress("unused") // Used via reflection.
        class SampleCommandLineProcessor : CommandLineProcessor {
          override val pluginId: String = "sample.compiler-plugin"

          override val pluginOptions: Collection<AbstractCliOption> = emptyList()

          override fun processOption(
            option: AbstractCliOption,
            value: String,
            configuration: CompilerConfiguration,
          ) {
            error("Unexpected config option: '${option.optionName}'")
          }
        }
        """,
        packageName = "sample",
        includeDefaultImports = false,
        extraImports =
          arrayOf(
            "org.jetbrains.kotlin.compiler.plugin.AbstractCliOption",
            "org.jetbrains.kotlin.compiler.plugin.CommandLineProcessor",
            "org.jetbrains.kotlin.config.CompilerConfiguration",
          ),
      )

    private fun contributionExtensionSource() =
      source(
        """
        class ExternalBindingsContributionExtension(
          private val pluginContext: IrPluginContext,
          compatContext: CompatContext,
        ) : MetroIrContributionExtension, CompatContext by compatContext {

          override fun contributeBindingContainers(
            scope: ClassId,
            callingDeclaration: IrDeclaration,
          ): List<IrClass> {
            if (scope != APP_SCOPE) {
              return emptyList()
            }

            val container = pluginContext.finderForBuiltinsCompat().findClass(EXTERNAL_BINDINGS) ?: return emptyList()
            return listOf(container.owner)
          }

          override fun lookupFqNames(scope: ClassId): Collection<FqName> {
            if (scope != APP_SCOPE) {
              return emptyList()
            }

            return listOf(EXTERNAL_BINDINGS.asSingleFqName())
          }

          class Factory : MetroIrContributionExtension.Factory {
            override fun create(
              pluginContext: IrPluginContext,
              compatContext: CompatContext,
              options: MetroOptions,
            ): MetroIrContributionExtension {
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

    private fun writePluginServiceFiles(rootDir: File) {
      val servicesDir = rootDir.resolve("sample-extension/src/main/resources/META-INF/services")
      servicesDir.mkdirs()

      servicesDir
        .resolve("org.jetbrains.kotlin.compiler.plugin.CompilerPluginRegistrar")
        .writeText("sample.SampleCompilerPluginRegistrar")
      servicesDir
        .resolve("org.jetbrains.kotlin.compiler.plugin.CommandLineProcessor")
        .writeText("sample.SampleCommandLineProcessor")
      servicesDir
        .resolve($$"dev.zacsweers.metro.compiler.api.ir.MetroIrContributionExtension$Factory")
        .writeText($$"sample.ExternalBindingsContributionExtension$Factory")
    }
  }
}
