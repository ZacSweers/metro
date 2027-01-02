// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
@file:Suppress("FunctionName")

package dev.zacsweers.metro.gradle

import com.autonomousapps.kit.GradleBuilder.build
import com.autonomousapps.kit.GradleBuilder.buildAndFail
import com.autonomousapps.kit.GradleProject
import com.autonomousapps.kit.gradle.Dependency.Companion.implementation
import com.google.common.truth.Truth.assertThat
import java.nio.file.Path
import kotlin.io.path.absolutePathString
import kotlin.io.path.exists
import kotlin.io.path.readText
import kotlin.io.path.writeText
import org.junit.Test

class GenerateGraphDependenciesTest {

  @Test
  fun `single extension writes the interface next to its source file`() {
    val project = ChainProject().gradleProject
    val result = build(project.rootDir, TASK, "--graph=ChildGraph", "--console=plain")

    val file = project.path("$SOURCE_DIR/ChildGraphDependencies.kt")
    assertThat(result.output).contains("Wrote ${file.absolutePathString()}")
    assertThat(result.output).contains("  test.ChildGraph: 6 accessors")
    val content = file.readText()
    assertThat(content).contains("interface ChildGraphDependencies {")
    assertThat(content).contains("@Named(name = \"api\")")
    assertThat(content).contains("val mapOfStringAndString: Map<String, String>")
    assertThat(content).contains("suspend fun clock(): Clock")

    // Tags can annotate a function but not a property.
    assertThat(content).contains("values = [\"a\", \"b\"]")
    assertThat(content).contains("fun tagsInt(): Int")
    assertThat(project.path("$SOURCE_DIR/GrandchildGraphDependencies.kt").exists()).isFalse()
  }

  @Test
  fun `generic dependencies use the extension parameters and their bounds`() {
    val project = GenericProject().gradleProject
    build(project.rootDir, TASK, "--graph=Child")
    val content = project.path("$SOURCE_DIR/ChildDependencies.kt").readText()
    assertThat(content)
      .contains("interface ChildDependencies<out X, in Y> where Y : Left, Y : Right")
    assertThat(content).contains("val boxOfX: Box<out X & Any>")
    assertThat(content).contains("val boxOfY: Box<in Y>")

    val parent = project.path("$SOURCE_DIR/Parent.kt")
    parent.writeText(
      parent.readText().replace("Parent<B, T>", "Parent<B, T> : ChildDependencies<T, B>"),
    )
    build(project.rootDir, "compileKotlin")
  }

  @Test
  fun `contribute cannot choose type arguments for a generic interface`() {
    val project = GenericProject().gradleProject
    val result = buildAndFail(project.rootDir, TASK, "--graph=Child", "--contribute")
    assertThat(result.output).contains("--contribute can't supply type arguments")
    assertThat(project.path("$SOURCE_DIR/ChildDependencies.kt").exists()).isFalse()
  }

  @Test
  fun `all generates every extension in a three-level chain`() {
    val project = ChainProject().gradleProject
    val result = build(project.rootDir, TASK, "--all", "--console=plain")

    val child = project.path("$SOURCE_DIR/ChildGraphDependencies.kt")
    val grandchild = project.path("$SOURCE_DIR/GrandchildGraphDependencies.kt")
    assertThat(result.output).contains("Wrote ${child.absolutePathString()}")
    assertThat(result.output).contains("Wrote ${grandchild.absolutePathString()}")

    // The child must pass Logger through even though only its grandchild uses it.
    assertThat(child.readText()).contains("val logger: Logger")
    val grandchildSource = grandchild.readText()
    assertThat(grandchildSource).contains("val childDep: ChildDep")
    assertThat(grandchildSource).contains("val logger: Logger")
  }

  @Test
  fun `contribute generates an interface the parent graph implements`() {
    val project = ChainProject().gradleProject
    build(project.rootDir, TASK, "--graph=ChildGraph", "--contribute", "--console=plain")

    val file = project.path("$SOURCE_DIR/ChildGraphDependencies.kt")
    val content = file.readText()
    assertThat(content)
      .contains("@ContributesTo(AppScope::class)\ninterface ChildGraphDependencies {")

    // Metro implements each accessor on AppGraph, so this proves every key resolves there.
    build(project.rootDir, "compileKotlin", "--console=plain")

    // AppGraph now implements the interface. A rerun must not count those members as its own.
    build(project.rootDir, TASK, "--graph=ChildGraph", "--contribute", "--console=plain")
    assertThat(file.readText()).isEqualTo(content)
  }

  @Test
  fun `generated interface supports a manual migration to a standalone graph`() {
    val project = ChainProject().gradleProject
    build(project.rootDir, TASK, "--graph=ChildGraph", "--console=plain")

    project
      .path("$SOURCE_DIR/AppGraph.kt")
      .writeText(
        """
        package test

        import dev.zacsweers.metro.*

        $APP_GRAPH_TYPES

        @DependencyGraph(AppScope::class)
        interface AppGraph : ChildGraphDependencies {
        ${APP_GRAPH_PROVIDERS.prependIndent("  ")}
        }
        """
          .trimIndent(),
      )
    project
      .path("$SOURCE_DIR/ChildGraph.kt")
      .writeText(
        """
        package test

        import dev.zacsweers.metro.*

        $CHILD_GRAPH_TYPES

        @DependencyGraph(ChildScope::class)
        interface ChildGraph {
          suspend fun consumer(): ChildConsumer
          val grandchildFactory: GrandchildGraph.Factory

          @Provides fun provideChildDep(): ChildDep = ChildDep()

          @DependencyGraph.Factory
          interface Factory {
            fun create(@Includes dependencies: ChildGraphDependencies): ChildGraph
          }
        }

        fun createChild(): ChildGraph {
          return createGraphFactory<ChildGraph.Factory>().create(createGraph<AppGraph>())
        }
        """
          .trimIndent(),
      )

    build(project.rootDir, "compileKotlin", "--console=plain")
  }

  @Test
  fun `extension from another module is written to the build directory`() {
    val fixture =
      object : MetroProject(multiplatform = false) {
        override fun buildGradleProject() = multiModuleProject {
          root {
            sources(
              source(
                """
                @DependencyGraph(AppScope::class)
                interface AppGraph {
                  @Provides fun provideClock(): Clock = Clock()
                }
                """,
                "AppGraph",
                "test",
                true,
                "lib.Clock",
              ),
            )
            dependencies(implementation(":lib"))
          }
          subproject("lib") {
            sources(
              source(
                """
                class Clock

                abstract class LoggedInScope private constructor()

                @GraphExtension(LoggedInScope::class)
                interface LoggedInGraph {
                  val clock: Clock

                  @GraphExtension.Factory
                  @ContributesTo(AppScope::class)
                  interface Factory {
                    fun create(): LoggedInGraph
                  }
                }
                """,
                "LoggedInGraph",
                packageName = "lib",
              ),
            )
          }
        }
      }
    val project = fixture.gradleProject

    val result = build(project.rootDir, ":$TASK", "--graph=LoggedInGraph", "--console=plain")

    val file =
      project.path("build/generated/metro/graphDependencies/main/lib/LoggedInGraphDependencies.kt")
    assertThat(result.output).contains("Wrote ${file.absolutePathString()}")
    assertThat(result.output)
      .contains(
        "The source file of lib.LoggedInGraph isn't in this project. Move the file next to it.",
      )
    assertThat(file.readText()).contains("package lib\n")
    assertThat(file.readText()).contains("  val clock: Clock\n")
  }

  @Test
  fun `the task leaves source files outside the project directory alone`() {
    val fixture =
      object : MetroProject(multiplatform = false) {
        override fun buildGradleProject() = multiModuleProject {
          root {
            sources(source("@GraphExtension interface SharedGraph", "SharedGraph"))
          }
          subproject("app") {
            sources(
              source("@DependencyGraph interface Parent { val shared: SharedGraph }", "Parent"),
            )
            buildScript {
              withKotlin(
                buildMetroBlock() +
                  """kotlin.sourceSets.named("main") { kotlin.srcDir("../src/main/kotlin") }""",
              )
            }
          }
        }
      }
    val project = fixture.gradleProject

    build(project.rootDir, ":app:$TASK", "--graph=SharedGraph")

    val file = "SharedGraphDependencies.kt"
    assertThat(project.path("$SOURCE_DIR/$file").exists()).isFalse()
    assertThat(project.path("app/build/generated/metro/graphDependencies/main/test/$file").exists())
      .isTrue()
  }

  @Test
  fun `output options change where and how the file is written`() {
    val project = ChainProject(explicitApiWarning = true).gradleProject
    val outputDir = project.path("generated")
    val file = outputDir.resolve("test/ChildGraphDependencies.kt")

    // Explicit API mode keeps public modifiers by default.
    build(project.rootDir, TASK, "--graph=ChildGraph", "--output-dir=generated", "--console=plain")
    assertThat(file.readText()).contains("public interface ChildGraphDependencies {")
    assertThat(file.readText()).contains("  public val cache: Cache\n")

    build(
      project.rootDir,
      TASK,
      "--graph=ChildGraph",
      "--output-dir=${outputDir.absolutePathString()}",
      "--no-explicit-api",
      "--console=plain",
    )
    assertThat(file.readText()).contains("\ninterface ChildGraphDependencies {")
    assertThat(file.readText()).doesNotContain("public ")

    build(
      project.rootDir,
      TASK,
      "--graph=test.ChildGraph",
      "--output-dir=generated",
      "--visibility=internal",
      "--console=plain",
    )
    assertThat(file.readText()).contains("internal interface ChildGraphDependencies {")
    assertThat(file.readText()).contains("  val cache: Cache\n")
    assertThat(file.readText()).doesNotContain("public ")

    val preview =
      build(project.rootDir, TASK, "--graph=GrandchildGraph", "--preview", "--console=plain")
    val wouldWrite = project.path("$SOURCE_DIR/GrandchildGraphDependencies.kt")
    assertThat(preview.output).contains("Would write ${wouldWrite.absolutePathString()}")
    assertThat(preview.output).contains("public interface GrandchildGraphDependencies {")
    assertThat(wouldWrite.exists()).isFalse()
  }

  @Test
  fun `missing reports fail with the command that enables them`() {
    val project = ChainProject(reportsEnabled = false).gradleProject

    val result = buildAndFail(project.rootDir, TASK, "--graph=ChildGraph", "--console=plain")

    assertThat(result.output).contains("No Metro graph reports found for compileKotlin.")
    val command =
      ":compileKotlin --rerun :$TASK --graph=ChildGraph -Pmetro.reportsDestination=metro"
    assertThat(result.output).contains("./gradlew $command")
    assertThat(result.task(":compileKotlin")).isNull()

    // The suggested command works with no reportsDestination in the buildscript.
    val enabled = build(project.rootDir, *command.split(" ").toTypedArray(), "--console=plain")
    val file = project.path("$SOURCE_DIR/ChildGraphDependencies.kt")
    assertThat(enabled.output).contains("Wrote ${file.absolutePathString()}")
  }

  @Test
  fun `bad selections fail with usage and available extensions`() {
    val project = ChainProject().gradleProject

    val unknown = buildAndFail(project.rootDir, TASK, "--graph=Nope", "--console=plain")
    assertThat(unknown.output).contains("No graph extension matches 'Nope'.")
    assertThat(unknown.output)
      .contains("Available graph extensions:\n  test.ChildGraph\n  test.GrandchildGraph")

    val neither = buildAndFail(project.rootDir, TASK, "--console=plain")
    assertThat(neither.output).contains("Pass exactly one of --graph=<name> or --all.")
    assertThat(neither.output).contains("Usage: ./gradlew :$TASK --graph=<name>")

    val both = buildAndFail(project.rootDir, TASK, "--graph=ChildGraph", "--all", "--console=plain")
    assertThat(both.output).contains("Pass exactly one of --graph=<name> or --all.")
  }

  @Test
  fun `hand-written files are not overwritten`() {
    val project = ChainProject().gradleProject
    val file = project.path("$SOURCE_DIR/ChildGraphDependencies.kt")
    val handWritten = "package test\n\ninterface ChildGraphDependencies\n"
    file.writeText(handWritten)

    val result = buildAndFail(project.rootDir, TASK, "--all", "--console=plain")

    assertThat(result.output)
      .contains(
        "test.ChildGraph: ${file.absolutePathString()} exists and wasn't generated by this task.",
      )
    assertThat(file.readText()).isEqualTo(handWritten)
    // Other extensions still get their files.
    val grandchild = project.path("$SOURCE_DIR/GrandchildGraphDependencies.kt")
    assertThat(result.output).contains("Wrote ${grandchild.absolutePathString()}")
  }

  @Test
  fun `colliding extension names are detected before writing`() {
    val project =
      object : MetroProject(multiplatform = false) {
          override fun sources() =
            listOf(
              source(
                """
        object Group { @GraphExtension interface Child }
        @GraphExtension interface GroupChild

        @DependencyGraph interface Parent {
          val nested: Group.Child
          val topLevel: GroupChild
        }
        """,
                "Parent",
              ),
            )
        }
        .gradleProject

    val file = project.path("$SOURCE_DIR/GroupChildDependencies.kt")
    val all = buildAndFail(project.rootDir, TASK, "--all")
    assertThat(all.output)
      .contains("test.Group.Child and test.GroupChild both generate GroupChildDependencies")
    assertThat(file.exists()).isFalse()

    build(project.rootDir, TASK, "--graph=Group.Child")
    val nested = file.readText()
    val single =
      buildAndFail(project.rootDir, "compileKotlin", "--rerun", TASK, "--graph=GroupChild")
    assertThat(single.output).contains("was generated for another extension")
    assertThat(file.readText()).isEqualTo(nested)
  }

  @Test
  fun `second run with the configuration cache uses fresh reports`() {
    val project =
      ChainProject(
          additionalGradleProperties =
            listOf(
              "org.gradle.configuration-cache=true",
              "org.gradle.configuration-cache.read-only=false",
            ),
        )
        .gradleProject
    val arguments =
      arrayOf(
        "compileKotlin",
        "--rerun",
        TASK,
        "--graph=ChildGraph",
        "--isolated-projects",
        "--console=plain",
      )

    val first = build(project.rootDir, *arguments)
    assertThat(first.output).contains("Configuration cache entry stored")
    val file = project.path("$SOURCE_DIR/ChildGraphDependencies.kt")
    assertThat(file.readText()).contains("val cache: Cache")
    val child = project.path("$SOURCE_DIR/ChildGraph.kt")
    child.writeText(child.readText().replace("val cache: Cache,", ""))

    val second = build(project.rootDir, *arguments)
    assertThat(second.output).contains("Reusing configuration cache")
    assertThat(file.readText()).doesNotContain("val cache: Cache")
  }

  private fun GradleProject.path(relativePath: String): Path =
    rootDir.toPath().resolve(relativePath)

  private class GenericProject : MetroProject(multiplatform = false) {
    override fun sources() =
      listOf(
        source(
          """
          interface Box<T>
          interface Left
          interface Right

          @DependencyGraph
          interface Parent<B, T> where B : Left, B : Right {
            val child: Child<T, B>

            @Provides fun output(): Box<out T & Any> = error("")
            @Provides fun input(): Box<in B> = error("")
          }

          @GraphExtension
          interface Child<out X, in Y> where Y : Left, Y : Right {
            val output: Box<out X & Any>
            val input: Box<in Y>
          }
          """,
          "Parent",
        ),
      )
  }

  /**
   * A root graph, a child extension, and a grandchild extension. Only the grandchild uses `Logger`
   * from the root.
   */
  private class ChainProject(
    reportsEnabled: Boolean = true,
    private val explicitApiWarning: Boolean = false,
    additionalGradleProperties: List<String> = emptyList(),
  ) :
    MetroProject(
      reportsEnabled = reportsEnabled,
      multiplatform = false,
      additionalGradleProperties = additionalGradleProperties,
    ) {
    override fun StringBuilder.onBuildScript() {
      appendLine("@OptIn(dev.zacsweers.metro.gradle.ExperimentalMetroGradleApi::class)")
      appendLine("metro { enableSuspendProviders.set(true) }")
      if (explicitApiWarning) {
        appendLine("kotlin { explicitApiWarning() }")
      }
    }

    override fun sources() =
      listOf(
        source(
          """
          $APP_GRAPH_TYPES

          @DependencyGraph(AppScope::class)
          interface AppGraph {
            val childFactory: ChildGraph.Factory

          ${APP_GRAPH_PROVIDERS.prependIndent("  ")}
          }
          """,
          "AppGraph",
        ),
        source(
          """
          $CHILD_GRAPH_TYPES

          @GraphExtension(ChildScope::class)
          interface ChildGraph {
            suspend fun consumer(): ChildConsumer
            val grandchildFactory: GrandchildGraph.Factory

            @Provides fun provideChildDep(): ChildDep = ChildDep()

            @GraphExtension.Factory
            interface Factory {
              fun create(): ChildGraph
            }
          }
          """,
          "ChildGraph",
        ),
      )
  }

  private companion object {
    const val TASK = "generateMainMetroGraphDependencies"
    const val SOURCE_DIR = "src/main/kotlin/test"

    val APP_GRAPH_TYPES =
      """
      @Target(AnnotationTarget.FUNCTION, AnnotationTarget.VALUE_PARAMETER)
      @Qualifier annotation class Tags(val group: String, vararg val values: String)

      class Cache

      class Clock

      interface Logger

      @Inject class RealLogger : Logger
      """
        .trimIndent()

    val APP_GRAPH_PROVIDERS =
      """
      @Binds val RealLogger.bindLogger: Logger

      @Provides @SingleIn(AppScope::class) fun provideCache(): Cache = Cache()

      @Multibinds(allowEmpty = true) val strings: Map<String, String>

      @Provides suspend fun provideClock(): Clock = Clock()

      @Provides @Named("api") fun provideApiUrl(): String = "https://example.com"

      @Provides @Tags("main", "a", "b") fun provideTagged(): Int = 3
      """
        .trimIndent()

    val CHILD_GRAPH_TYPES =
      """
      abstract class ChildScope private constructor()

      abstract class GrandchildScope private constructor()

      class ChildDep

      @Inject
      class ChildConsumer(
        val cache: Cache,
        val clock: Clock,
        val strings: Map<String, String>,
        @Named("api") apiUrl: String,
        @Tags("main", "a", "b") tagged: Int,
      )

      @Inject class GrandchildConsumer(val logger: Logger, val childDep: ChildDep)

      @GraphExtension(GrandchildScope::class)
      interface GrandchildGraph {
        val consumer: GrandchildConsumer

        @GraphExtension.Factory
        interface Factory {
          fun create(): GrandchildGraph
        }
      }
      """
        .trimIndent()
  }
}
