// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.gradle

import com.autonomousapps.kit.GradleBuilder.build
import com.autonomousapps.kit.GradleProject
import com.autonomousapps.kit.gradle.Dependency
import com.autonomousapps.kit.gradle.Plugin
import com.google.common.truth.Truth.assertThat
import dev.zacsweers.metro.gradle.incremental.BaseIncrementalCompilationTest
import org.gradle.testkit.runner.TaskOutcome
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

@RunWith(Parameterized::class)
class HeaderModeKmpTest(target: KmpTarget) :
  BaseIncrementalCompilationTest(target, requiresMultiplatformIc = false) {
  private val compilerVersion = getTestCompilerToolingVersion()
  private val supportsHeaderType = compilerVersion >= KotlinToolingVersion("2.4.0-dev-2124")

  @Test
  fun consumerResolvesContributionsFromHeaders() {
    assumeTrue(compilerVersion >= KotlinToolingVersion("2.3.20"))
    val type =
      if (supportsHeaderType) {
        "any"
      } else {
        null
      }
    compileConsumer(project(type))
  }

  @Test
  fun publicInlineFunctionKeepsMetroMetadataInCompilationHeaders() {
    assumeTrue(supportsHeaderType)
    compileConsumer(project("compilation", withInlineFunction = true))
  }

  @Test
  fun changedConstructorInHeaderInvalidatesConsumerGraph() {
    assumeTrue(compilerVersion >= KotlinToolingVersion("2.3.21"))
    val project = project(type = null)
    project.compileKotlin()

    modifyKotlinFile(
      project.rootDir.resolve("producer"),
      packageName = "test",
      fileName = "Message.kt",
      content =
        """
        package test

        import dev.zacsweers.metro.*

        interface Message

        @ContributesBinding(AppScope::class)
        @Inject class Greeting(val dependency: Unbound) : Message
        """
          .trimIndent(),
    )
    val result = project.compileKotlinAndFail()
    assertThat(result.task(compileTaskFor("producer"))?.outcome).isEqualTo(TaskOutcome.SUCCESS)
    assertThat(result.task(compileTaskFor())?.outcome).isEqualTo(TaskOutcome.FAILED)
    assertThat(result.output).contains("[Metro/MissingBinding] No binding found for Unbound")
    assertThat(result.output).contains("trace (in test.AppGraph)")
  }

  @Test
  fun consumerDiscoversCircuitFactoryAndSerializerFromHeader() {
    assumeTrue(target == KmpTarget.JVM)
    assumeTrue(getTestCompilerToolingVersion() >= KotlinToolingVersion("2.4.0"))
    val compose = Plugin("org.jetbrains.kotlin.plugin.compose", getTestCompilerVersion())
    val serialization =
      Plugin("org.jetbrains.kotlin.plugin.serialization", getTestCompilerVersion())
    val circuit = getTestCircuitVersion()
    val runtime = Dependency.implementation("com.slack.circuit:circuit-runtime-presenter:$circuit")
    val annotations =
      Dependency.implementation("com.slack.circuit:circuit-codegen-annotations:$circuit")
    val serializers = Dependency.implementation("com.slack.circuit:circuit-serialization:$circuit")
    val fixture =
      object : MetroProject(multiplatform = false) {
        override fun buildGradleProject() = multiModuleProject {
          root {
            plugins(GradlePlugins.Kotlin.jvm(), compose, GradlePlugins.metro)
            dependencies(Dependency.implementation(":producer"), runtime, serializers)
            sources(
              source(
                """
                import com.slack.circuit.runtime.presenter.Presenter
                import com.slack.circuit.serialization.CircuitSerializerRegistration

                @DependencyGraph(AppScope::class) interface AppGraph {
                  val presenters: Set<Presenter.Factory>
                  val registrations: Set<CircuitSerializerRegistration>
                }
                """,
              ),
            )
          }
          subproject("producer") {
            plugins(GradlePlugins.Kotlin.jvm(), compose, serialization, GradlePlugins.metro)
            dependencies(runtime, annotations, serializers)
            buildScript {
              withKotlin(
                """
                kotlin.compilerOptions.freeCompilerArgs.add("-Xheader-mode")
                @OptIn(dev.zacsweers.metro.gradle.ExperimentalMetroGradleApi::class)
                metro { enableCircuitCodegen.set(true) }
                """
                  .trimIndent(),
              )
            }
            sources(
              source(
                """
                import androidx.compose.runtime.Composable
                import com.slack.circuit.codegen.annotations.CircuitInject
                import com.slack.circuit.runtime.CircuitUiState
                import com.slack.circuit.runtime.presenter.Presenter
                import com.slack.circuit.runtime.screen.Screen
                import com.slack.circuit.serialization.CircuitSerializable
                import kotlinx.serialization.Serializable

                @CircuitSerializable(AppScope::class) @Serializable object Home : Screen
                object State : CircuitUiState
                @Inject @CircuitInject(Home::class, AppScope::class)
                class HomePresenter : Presenter<State> {
                  @Composable override fun present(): State = State
                }
                """,
              ),
            )
          }
        }
      }

    val result = build(fixture.gradleProject.rootDir, ":compileKotlin")
    assertThat(result.task(":producer:compileKotlin")?.outcome).isEqualTo(TaskOutcome.SUCCESS)
    assertThat(result.task(":compileKotlin")?.outcome).isEqualTo(TaskOutcome.SUCCESS)
  }

  @Test
  fun nativeFirOnlyCompilationWarnsOnce() {
    assumeTrue(target == KmpTarget.NATIVE_HOST)
    // https://youtrack.jetbrains.com/issue/KT-88165
    assumeTrue(compilerVersion >= KotlinToolingVersion("2.4.20-RC"))
    val project = project("compilation")
    val task = compileTaskFor("producer")
    val result = build(project.rootDir, task)
    assertThat(result.task(task)?.outcome).isEqualTo(TaskOutcome.SUCCESS)

    val warnings = result.output.lines().filter { it.contains(FIR_ONLY_WARNING) }
    assertThat(warnings).hasSize(1)
    assertThat(warnings.single()).contains("-Xheader-mode-type=any")
  }

  private fun compileConsumer(project: GradleProject) {
    val tasks = buildList {
      add(target.compileTaskName)
      if (target == KmpTarget.WASM_JS) {
        add("compileKotlinWasmWasi")
      }
    }
    val result = build(project.rootDir, *tasks.toTypedArray())
    for (task in tasks) {
      assertThat(result.task(":producer:$task")?.outcome).isEqualTo(TaskOutcome.SUCCESS)
      assertThat(result.task(":$task")?.outcome).isEqualTo(TaskOutcome.SUCCESS)
    }
    assertThat(result.output).doesNotContain(FIR_ONLY_WARNING)
  }

  private fun project(type: String?, withInlineFunction: Boolean = false): GradleProject {
    val gradleProperties = buildList {
      add("org.gradle.caching=false")
      val webTarget = target == KmpTarget.JS || target == KmpTarget.WASM_JS
      if (webTarget && compilerVersion < KotlinToolingVersion("2.3.21")) {
        // Kotlin 2.3.20 cannot cache generated top-level declarations on JS or Wasm.
        add("kotlin.incremental.js=false")
        add("kotlin.incremental.js.klib=false")
      }
    }
    return object : MetroProject(additionalGradleProperties = gradleProperties) {
        override fun StringBuilder.onBuildScript() {
          appendLine("if (path == \":producer\") {")
          appendLine("  kotlin.compilerOptions {")
          appendLine("    freeCompilerArgs.add(\"-Xheader-mode\")")
          if (type != null) {
            appendLine("    freeCompilerArgs.add(\"-Xheader-mode-type=$type\")")
          }
          if (target == KmpTarget.NATIVE_HOST) {
            appendLine("    allWarningsAsErrors.set(true)")
          }
          appendLine("  }")
          appendLine("}")
        }

        override fun multiplatformTargetsBlock(): String {
          if (target != KmpTarget.WASM_JS) {
            return super.multiplatformTargetsBlock()
          }

          val wasiRuntime =
            if (compilerVersion >= KotlinToolingVersion("2.5.0")) {
              "wasmtime()"
            } else {
              "nodejs()"
            }
          return """
            kotlin {
              @OptIn(org.jetbrains.kotlin.gradle.ExperimentalWasmDsl::class)
              wasmJs { nodejs() }
              @OptIn(org.jetbrains.kotlin.gradle.ExperimentalWasmDsl::class)
              wasmWasi { $wasiRuntime }
            }

          """
            .trimIndent()
        }

        override fun buildGradleProject() = multiModuleProject {
          root {
            dependencies(Dependency.implementation(":producer"))
            sources(
              source(
                """
                @DependencyGraph(AppScope::class)
                interface AppGraph {
                  val message: Message
                }

                fun message(): Message = createGraph<AppGraph>().message
                """,
              ),
            )
            if (withInlineFunction) {
              sources(source("fun fromLibrary(): Message = withMessage { it }"))
            }
          }
          subproject("producer") {
            sources(
              source(
                """
                interface Message

                @ContributesBinding(AppScope::class)
                @Inject class Greeting : Message
                """,
              ),
              // A full compilation would fail graph validation in the producer.
              source(
                """
                interface Unbound

                @DependencyGraph
                interface IncompleteGraph {
                  val missing: Unbound
                }
                """,
              ),
            )
            if (withInlineFunction) {
              sources(
                source(
                  """
                  @DependencyGraph(AppScope::class)
                  interface LibraryGraph {
                    val message: Message
                  }

                  inline fun <T> withMessage(block: (Message) -> T): T =
                    block(createGraph<LibraryGraph>().message)
                  """,
                ),
              )
            }
          }
        }
      }
      .gradleProject
  }

  companion object {
    private const val FIR_ONLY_WARNING =
      "Metro may not work correctly with FIR-only header compilation."

    @JvmStatic
    @Parameterized.Parameters(name = "{0}")
    fun targets(): List<KmpTarget> = KmpTarget.selectedTargets()
  }
}
