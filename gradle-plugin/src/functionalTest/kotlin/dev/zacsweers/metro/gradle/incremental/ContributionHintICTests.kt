// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.gradle.incremental

import com.autonomousapps.kit.GradleProject
import com.autonomousapps.kit.gradle.Dependency
import com.google.common.truth.Truth.assertThat
import dev.zacsweers.metro.gradle.KmpTarget
import dev.zacsweers.metro.gradle.KotlinToolingVersion
import dev.zacsweers.metro.gradle.MetroProject
import dev.zacsweers.metro.gradle.classLoader
import dev.zacsweers.metro.gradle.getTestCompilerToolingVersion
import dev.zacsweers.metro.gradle.invokeMain
import dev.zacsweers.metro.gradle.source
import dev.zacsweers.metro.gradle.supportsTopLevelFirGen
import java.io.File
import java.net.URLClassLoader
import org.gradle.testkit.runner.TaskOutcome
import org.junit.Assume.assumeFalse
import org.junit.Assume.assumeTrue
import org.junit.Test

class ContributionHintICTests :
  BaseIncrementalCompilationTest(
    target = KmpTarget.JVM,
    requiresMultiplatformIc = false,
  ) {

  @Test
  fun boundClassScopeChangesRecompileConsumer() {
    val fixture =
      object :
        MetroProject(
          multiplatform = false,
          additionalGradleProperties =
            listOf("kotlin.build.report.output=file", "org.gradle.caching=false"),
        ) {
        override fun buildGradleProject() = multiModuleProject {
          root {
            dependencies(Dependency.implementation(":lib"))
            sources(
              source(
                """
                @DependencyGraph(AppScope::class, bindingContainers = [TargetBindings::class])
                interface AppGraph {
                  val target: ITarget
                }

                fun main(): Boolean {
                  val graph = createGraph<AppGraph>()
                  return graph.target === graph.target
                }
                """,
                "AppGraph",
              ),
            )
          }
          subproject("lib") {
            sources(
              source("interface ITarget"),
              source(
                """
                @BindingContainer
                interface TargetBindings {
                  @Binds fun bindTarget(target: Target): ITarget
                }
                """,
              ),
              source(
                """
                @Inject class Target : ITarget
                """,
              ),
            )
          }
        }
      }
    val project = fixture.gradleProject
    project.compileKotlin(task = ":compileKotlin")
    assertThat(project.invokeMain<Boolean>(className = "test.AppGraphKt", target = null)).isFalse()

    val targetFile = project.rootDir.resolve("lib/src/main/kotlin/test/Target.kt")
    val originalSource = targetFile.readText()
    val scopedSource =
      originalSource.replace("class Target", "@SingleIn(AppScope::class)\nclass Target")
    val reportsDir = project.rootDir.resolve("build/reports/kotlin-build")

    for (scoped in listOf(true, false)) {
      targetFile.writeText(
        if (scoped) {
          scopedSource
        } else {
          originalSource
        },
      )
      val previousReports = reportsDir.listFiles().orEmpty().toSet()
      val result = project.compileKotlin(task = ":compileKotlin")
      assertThat(result.task(":compileKotlin")?.outcome).isEqualTo(TaskOutcome.SUCCESS)

      val report = reportsDir.listFiles().orEmpty().single { it !in previousReports }
      assertThat(report.readText()).doesNotContain("Non-incremental compilation will be performed")
      assertThat(report.readText()).doesNotContain("IC_FAILED_TO_COMPILE_INCREMENTALLY")
      assertThat(compiledSourceNames(report, ":lib:compileKotlin")).contains("Target.kt")
      assertThat(compiledSourceNames(report, ":compileKotlin")).contains("AppGraph.kt")
      assertThat(project.invokeMain<Boolean>(className = "test.AppGraphKt", target = null))
        .isEqualTo(scoped)
    }
  }

  // https://github.com/ZacSweers/metro/issues/3017
  @Test
  fun upstreamBindingConstructorChangeRecompilesGraphAndDirectCaller() {
    assumeFirHintsSupported()
    val fixture =
      object :
        MetroProject(
          multiplatform = false,
          // A cached compile task wouldn't report which sources Kotlin compiled.
          additionalGradleProperties =
            listOf("kotlin.build.report.output=file", "org.gradle.caching=false"),
        ) {
        override fun buildGradleProject() = multiModuleProject {
          root {
            dependencies(Dependency.implementation(":lib"))
            sources(
              source(
                """
                @DependencyGraph(AppScope::class)
                interface AppGraph {
                  val foo: lib.Foo
                }

                fun main() = createGraph<AppGraph>().foo.javaClass == directFoo().javaClass
                """,
              ),
              source(
                "fun directFoo(): lib.Foo = lib.FooImpl(lib.Bar())",
                "DirectCaller",
                includeDefaultImports = false,
              ),
              source("fun unrelated() = 1", includeDefaultImports = false),
            )
          }
          subproject("lib") {
            sources(
              source(
                """
                interface Foo
                @Inject class Bar
                @Inject class Baz

                @ContributesBinding(AppScope::class)
                @Inject class FooImpl(val bar: Bar) : Foo
                """,
                packageName = "lib",
              ),
            )
          }
        }
      }

    val project = fixture.gradleProject
    project.compileKotlin(":compileKotlin")
    val reportsDir = project.rootDir.resolve("build/reports/kotlin-build")
    val initialReports = reportsDir.listFiles().orEmpty().toSet()
    val foo = project.rootDir.resolve("lib/src/main/kotlin/lib/Foo.kt")
    // The default keeps the direct call valid after the one-argument JVM constructor is removed.
    foo.writeText(foo.readText().replace("val bar: Bar", "val bar: Bar, val baz: Baz = Baz()"))

    project.compileKotlin(":compileKotlin")
    val report = reportsDir.listFiles().orEmpty().single { it !in initialReports }
    assertThat(compiledMainSources(report)).containsExactly("AppGraph.kt", "DirectCaller.kt")
    assertThat(project.invokeMain<Boolean>("test.AppGraphKt", target = null)).isTrue()
  }

  // https://github.com/ZacSweers/metro/issues/2890
  @Test
  fun unrelatedPrivateEditDoesNotRecompileInjectOnlyFiles() {
    assumeFirHintsSupported()
    val fixture =
      object :
        MetroProject(
          multiplatform = false,
          additionalGradleProperties = listOf("kotlin.build.report.output=file"),
        ) {
        override fun sources() =
          listOf(
            source(
              """
              @DependencyGraph(AppScope::class)
              interface AppGraph {
                val value: Value
              }

              fun main(): String = createGraph<AppGraph>().value.value()
              """,
              "Main",
            ),
          ) + injectionAndContributionSources()
      }

    val compiledSources = compileAfterUnrelatedEdit(fixture.gradleProject, "contributed")
    assertInjectionOnlyFilesSkipped(compiledSources)
  }

  private fun injectionAndContributionSources() =
    listOf(
      source("@Inject class ClassInjected", "ClassInjected"),
      source("class ConstructorInjected @Inject constructor()", "ConstructorInjected"),
      source(
        """
        class MemberInjected {
          @Inject lateinit var value: String
        }
        """,
        "MemberInjected",
      ),
      source(
        """
        interface Value {
          fun value(): String
        }

        @Inject
        @ContributesBinding(AppScope::class)
        class ContributedValue : Value {
          override fun value(): String = "contributed"
        }
        """,
        "ContributedValue",
      ),
      source("private fun unrelated(): String = \"before\"", "Unrelated"),
    )

  private fun compileAfterUnrelatedEdit(project: GradleProject, expected: String): Set<String> {
    val firstBuild = project.compileKotlin(":compileKotlin", false, "--no-build-cache")
    assertThat(firstBuild.task(":compileKotlin")?.outcome).isEqualTo(TaskOutcome.SUCCESS)
    assertThat(project.invokeMain<String>(target = null)).isEqualTo(expected)
    val reportsDir = project.rootDir.resolve("build/reports/kotlin-build")
    val initialReports = reportsDir.listFiles().orEmpty().toSet()
    assertThat(initialReports).isNotEmpty()

    project.rootDir
      .resolve("src/main/kotlin/test/Unrelated.kt")
      .writeText("package test\nprivate fun unrelated(): String = \"after\"\n")

    val secondBuild = project.compileKotlin(":compileKotlin", false, "--no-build-cache")
    assertThat(secondBuild.task(":compileKotlin")?.outcome).isEqualTo(TaskOutcome.SUCCESS)
    val report = reportsDir.listFiles().orEmpty().single { it !in initialReports }
    val compiledSources = compiledMainSources(report)
    assertThat(compiledSources).contains("Unrelated.kt")
    assertThat(project.invokeMain<String>(target = null)).isEqualTo(expected)

    return compiledSources
  }

  private fun assertInjectionOnlyFilesSkipped(compiledSources: Set<String>) {
    assertThat(compiledSources)
      .containsNoneOf("ClassInjected.kt", "ConstructorInjected.kt", "MemberInjected.kt")
  }

  // https://github.com/ZacSweers/metro/issues/2890
  @Test
  fun incrementalMainCompilationPreservesContributionHintsForTestGraphs() {
    assumeFirHintsSupported()
    val fixture =
      object : MetroProject(multiplatform = false) {
        override fun sources() =
          listOf(
            source(
              """
              interface Value {
                fun value(): String
              }

              @Inject
              @ContributesBinding(AppScope::class)
              class ContributedValue : Value {
                override fun value(): String = "contributed"
              }
              """,
              "ContributedValue",
            ),
            source(
              """
              @GraphExtension
              interface ChildGraph {
                val message: String

                @GraphExtension.Factory
                @ContributesTo(AppScope::class)
                interface Factory {
                  fun createChild(@Provides message: String): ChildGraph
                }
              }
              """,
              "ChildGraph",
            ),
            source("private fun unrelated(): String = \"before\"", "Unrelated"),
            dev.zacsweers.metro.gradle.source(
              """
              @DependencyGraph(AppScope::class)
              interface TestGraph {
                val value: Value
              }

              fun main(): String {
                val graph = createGraph<TestGraph>()
                return graph.value.value() + ":" + graph.createChild("child").message
              }
              """,
              "TestGraph",
              sourceSet = "test",
            ),
          )
      }

    val project = fixture.gradleProject
    val firstBuild = project.compileKotlin(":compileKotlin", false, "--no-build-cache")
    assertThat(firstBuild.task(":compileKotlin")?.outcome).isEqualTo(TaskOutcome.SUCCESS)
    assertThat(firstBuild.task(":compileTestKotlin")).isNull()

    project.rootDir
      .resolve("src/main/kotlin/test/Unrelated.kt")
      .writeText("package test\nprivate fun unrelated(): String = \"after\"\n")

    val secondBuild = project.compileKotlin(":compileKotlin", false, "--no-build-cache")
    assertThat(secondBuild.task(":compileKotlin")?.outcome).isEqualTo(TaskOutcome.SUCCESS)
    assertThat(secondBuild.task(":compileTestKotlin")).isNull()

    val testBuild = project.compileKotlin(":compileTestKotlin", false, "--no-build-cache")
    assertThat(testBuild.task(":compileKotlin")?.outcome).isEqualTo(TaskOutcome.UP_TO_DATE)
    assertThat(testBuild.task(":compileTestKotlin")?.outcome).isEqualTo(TaskOutcome.SUCCESS)
    val testClasses = project.rootDir.resolve("build/classes/kotlin/test")
    URLClassLoader(arrayOf(testClasses.toURI().toURL()), project.classLoader(target = null)).use {
      val value = it.loadClass("test.TestGraphKt").getMethod("main").invoke(null)
      assertThat(value).isEqualTo("contributed:child")
    }
  }

  // https://github.com/ZacSweers/metro/issues/2890
  @Test
  fun explicitlyEnabledTopLevelInjectionSurvivesIncrementalEdits() {
    assumeFirHintsSupported()
    val fixture =
      object :
        MetroProject(
          multiplatform = false,
          additionalGradleProperties = listOf("kotlin.build.report.output=file"),
        ) {
        override fun StringBuilder.onBuildScript() {
          appendLine(
            """
            @OptIn(dev.zacsweers.metro.gradle.DelicateMetroGradleApi::class)
            metro {
              enableTopLevelFunctionInjection.set(true)
            }
            """
              .trimIndent(),
          )
        }

        override fun sources() =
          listOf(
            source("@Inject fun message(): String = \"before\"", "Message"),
            source(
              """
              @DependencyGraph(AppScope::class)
              interface AppGraph {
                val message: Message
                val value: Value
              }

              fun main(): String {
                val graph = createGraph<AppGraph>()
                return graph.message() + ":" + graph.value.value()
              }
              """,
              "Main",
            ),
          ) + injectionAndContributionSources()
      }

    val project = fixture.gradleProject
    val compiledSources = compileAfterUnrelatedEdit(project, "before:contributed")
    if (getTestCompilerToolingVersion() >= KotlinToolingVersion("2.5.20-dev-6103")) {
      assertInjectionOnlyFilesSkipped(compiledSources)
    }

    // Adding a dependency forces Metro to update the generated wrapper's constructor.
    val messageFile = project.rootDir.resolve("src/main/kotlin/test/Message.kt")
    messageFile.writeText(
      messageFile
        .readText()
        .replace(
          "message(): String = \"before\"",
          "message(value: Value): String = value.value()",
        ),
    )

    val thirdBuild = project.compileKotlin(":compileKotlin", false, "--no-build-cache")
    assertThat(thirdBuild.task(":compileKotlin")?.outcome).isEqualTo(TaskOutcome.SUCCESS)
    assertThat(project.invokeMain<String>(target = null)).isEqualTo("contributed:contributed")
  }

  // https://github.com/ZacSweers/metro/issues/3098
  @Test
  fun originInUnmodifiedFileOnIncrementalBuild() {
    assumeFirHintsSupported()
    val fixture =
      object : MetroProject(multiplatform = false) {
        override fun sources() =
          listOf(
            source("interface Service\nclass OriginTrigger", "OriginTrigger"),
            source(
              """
              @Origin(OriginTrigger::class)
              @ContributesBinding(AppScope::class)
              @Inject
              class ContributedService : Service
              """,
              "ContributedService",
            ),
            source(
              """
              @DependencyGraph(AppScope::class)
              interface AppGraph {
                val service: Service
              }

              fun main(): String = createGraph<AppGraph>().service.javaClass.simpleName
              """,
              "Main",
            ),
          )
      }

    val project = fixture.gradleProject
    val firstBuild = project.compileKotlin(":compileKotlin", false, "--no-build-cache")
    assertThat(firstBuild.task(":compileKotlin")?.outcome).isEqualTo(TaskOutcome.SUCCESS)
    assertThat(project.invokeMain<String>(target = null)).isEqualTo("ContributedService")

    val main = project.rootDir.resolve("src/main/kotlin/test/Main.kt")
    val updatedMembers =
      """
      val service: Service
      val tag: String

      companion object {
        @Provides fun tag(): String = "updated"
      }
      """
        .trimIndent()
    main.writeText(main.readText().replace("val service: Service", updatedMembers))

    val secondBuild = project.compileKotlin(":compileKotlin", false, "--no-build-cache")
    assertThat(secondBuild.task(":compileKotlin")?.outcome).isEqualTo(TaskOutcome.SUCCESS)
    assertThat(project.invokeMain<String>(target = null)).isEqualTo("ContributedService")
  }

  private fun assumeFirHintsSupported() {
    val selectedTarget = System.getProperty("metro.functionalTestKmpTarget")
    assumeTrue(selectedTarget == null || selectedTarget == "jvm")
    assumeTrue(getTestCompilerToolingVersion().supportsTopLevelFirGen())
  }

  private fun compiledMainSources(report: File): Set<String> {
    val sources = mutableSetOf<String>()
    var inMainCompilation = false
    var inIteration = false
    for (line in report.readLines()) {
      val text = line.trim()
      if (text.startsWith("Compilation log for task ")) {
        inMainCompilation = text == "Compilation log for task ':compileKotlin':"
        inIteration = false
        continue
      }
      if (!inMainCompilation) {
        continue
      }
      if (text == "Compile iteration:") {
        inIteration = true
        continue
      }
      if (inIteration) {
        val sourcePath = text.substringBefore(" <- ")
        if (sourcePath.endsWith(".kt")) {
          sources += File(sourcePath).name
        } else {
          inIteration = false
        }
      }
    }
    return sources
  }

  @Test
  fun contributionScopeArgumentChangeRemovesOldIrHint() {
    val selectedTarget = System.getProperty("metro.functionalTestKmpTarget")
    assumeTrue(selectedTarget == null || selectedTarget == "jvm")
    assumeFalse(
      "IR contribution hints are only supported before FIR contribution hint generation became required",
      getTestCompilerToolingVersion().supportsTopLevelFirGen(),
    )

    val fixture =
      object : MetroProject(multiplatform = false) {
        val appGraph =
          source(
            """
            @DependencyGraph(AppScope::class)
            interface AppGraph {
              val target: Target
            }

            @Inject
            class Target(val string: String)
            """
              .trimIndent(),
          )

        val bindingContainer =
          source(
            """
            class AnotherScope
            class RetainedScope

            @BindingContainer
            @ContributesTo(AppScope::class)
            @ContributesTo(RetainedScope::class)
            class StringModule {
              @Provides fun provideString(): String = "test"
            }
            """
              .trimIndent(),
          )

        val changedContribution =
          """
          class AnotherScope
          class RetainedScope

          @BindingContainer
          @ContributesTo(AnotherScope::class)
          @ContributesTo(RetainedScope::class)
          class StringModule {
            @Provides fun provideString(): String = "test"
          }
          """
            .trimIndent()

        val retainedGraph =
          source(
            """
            @DependencyGraph(RetainedScope::class)
            interface RetainedGraph {
              val string: String
            }
            """
              .trimIndent(),
          )

        override fun StringBuilder.onBuildScript() {
          appendLine(
            """
            @OptIn(
              dev.zacsweers.metro.gradle.DelicateMetroGradleApi::class,
              dev.zacsweers.metro.gradle.ExperimentalMetroGradleApi::class,
            )
            metro {
              generateContributionHintsInFir.set(false)
            }
            """
              .trimIndent(),
          )
        }

        override fun buildGradleProject() = multiModuleProject {
          root {
            sources(appGraph)
            dependencies(Dependency.implementation(":lib"))
          }
          subproject("lib") { sources(bindingContainer) }
          subproject("retained") {
            sources(retainedGraph)
            dependencies(Dependency.implementation(":lib"))
          }
        }
      }

    val project = fixture.gradleProject
    val libProject = project.subprojects.first { it.name == "lib" }

    val firstBuild = project.compileKotlin(task = ":compileKotlin")
    assertThat(firstBuild.task(":compileKotlin")?.outcome).isEqualTo(TaskOutcome.SUCCESS)
    val firstRetainedBuild = project.compileKotlin(task = ":retained:compileKotlin")
    assertThat(firstRetainedBuild.task(":retained:compileKotlin")?.outcome)
      .isEqualTo(TaskOutcome.SUCCESS)

    libProject.modify(
      rootDir = project.rootDir,
      source = fixture.bindingContainer,
      content = fixture.changedContribution,
      sourceSet = "main",
    )

    val secondBuild = project.compileKotlinAndFail(task = ":compileKotlin")
    assertThat(secondBuild.output).contains("[Metro/MissingBinding]")
    val secondRetainedBuild = project.compileKotlin(task = ":retained:compileKotlin")
    assertThat(secondRetainedBuild.task(":retained:compileKotlin")?.outcome)
      .isEqualTo(TaskOutcome.SUCCESS)
  }
}
