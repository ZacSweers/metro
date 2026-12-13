// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.idea

import com.intellij.application.options.CodeStyle
import com.intellij.codeInsight.intention.IntentionAction
import com.intellij.openapi.components.service
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import dev.zacsweers.metro.idea.index.MetroResolutionService
import org.jetbrains.kotlin.idea.KotlinFileType
import org.jetbrains.kotlin.psi.KtFile

/** Exercises the rewrite from a graph extension to a standalone graph and where it's offered. */
class ConvertGraphExtensionIntentionTest : BasePlatformTestCase() {
  override fun setUp() {
    super.setUp()
    project.setMetroOptions()
    module.addMetroRuntimeLibrary()
    module.addKotlinStdlibLibrary()

    // The platform reformats edited ranges, so fixtures use Metro's two-space indent.
    val settings = CodeStyle.createTestSettings(CodeStyle.getSettings(project))
    val indentOptions = settings.getIndentOptions(KotlinFileType.INSTANCE)
    indentOptions.INDENT_SIZE = 2
    indentOptions.TAB_SIZE = 2
    CodeStyle.setTemporarySettings(project, settings)
  }

  override fun tearDown() {
    try {
      CodeStyle.dropTemporarySettings(project)
    } finally {
      super.tearDown()
    }
  }

  fun testFactoryAccessorInSameFile() {
    addDependencies()
    val file =
      configureGraphFile(
        """
        @DependencyGraph(AppScope::class)
        interface AppGraph {
          val childFactory: ChildGraph.Factory

          @Provides fun provideLogger(): Logger = Logger()
        }

        @GraphExtension(scope = ChildScope::class)
        interface <caret>ChildGraph {
          val logger: Logger

          @GraphExtension.Factory
          interface Factory {
            fun create(@Provides value: Int): ChildGraph
          }
        }
        """,
      )
    myFixture.checkPreviewAndLaunchAction(intention())
    assertEquals(
      expectedSource(
        """
        @DependencyGraph(AppScope::class)
        interface AppGraph : ChildGraphDependencies {
          @Provides fun provideLogger(): Logger = Logger()
        }

        @DependencyGraph(scope = ChildScope::class)
        interface ChildGraph {
          val logger: Logger

          @DependencyGraph.Factory
          interface Factory {
            fun create(@Includes dependencies: ChildGraphDependencies, @Provides value: Int): ChildGraph
          }
        }
        """,
      ),
      file.text,
    )
  }

  fun testDirectAccessorGetsANewFactory() {
    addDependencies()
    val file =
      configureGraphFile(
        """
        @DependencyGraph(AppScope::class)
        interface AppGraph {
          val child: ChildGraph
        }

        @GraphExtension(ChildScope::class)
        interface <caret>ChildGraph
        """,
      )
    myFixture.checkPreviewAndLaunchAction(intention())
    assertEquals(
      expectedSource(
        """
        @DependencyGraph(AppScope::class)
        interface AppGraph : ChildGraphDependencies

        @DependencyGraph(ChildScope::class)
        interface ChildGraph {
          @DependencyGraph.Factory
          fun interface Factory {
            fun create(@Includes dependencies: ChildGraphDependencies): ChildGraph
          }
        }
        """,
      ),
      file.text,
    )
  }

  fun testCaretOnAnnotationKeepsParentComments() {
    addDependencies()
    val file =
      configureGraphFile(
        """
        @DependencyGraph(AppScope::class)
        interface AppGraph {
          val child: ChildGraph

          // Keep this note.
        }

        @Graph<caret>Extension(ChildScope::class)
        interface ChildGraph {
          @GraphExtension.Factory
          fun interface Factory {
            fun create(): ChildGraph
          }
        }
        """,
      )
    myFixture.checkPreviewAndLaunchAction(intention())
    val text = file.text
    assertTrue(
      text,
      text.contains(
        "interface AppGraph : ChildGraphDependencies {\n  // Keep this note.\n}\n\n" +
          "@DependencyGraph(ChildScope::class)",
      ),
    )
  }

  fun testFactorySupertypeIsReplaced() {
    addDependencies()
    val file =
      configureGraphFile(
        """
        @DependencyGraph(AppScope::class)
        interface AppGraph : ChildGraph.Factory

        @GraphExtension(ChildScope::class)
        interface <caret>ChildGraph {
          @GraphExtension.Factory
          fun interface Factory {
            fun createChild(): ChildGraph
          }
        }
        """,
      )
    myFixture.checkPreviewAndLaunchAction(intention())
    assertEquals(
      expectedSource(
        """
        @DependencyGraph(AppScope::class)
        interface AppGraph : ChildGraphDependencies

        @DependencyGraph(ChildScope::class)
        interface ChildGraph {
          @DependencyGraph.Factory
          fun interface Factory {
            fun createChild(@Includes dependencies: ChildGraphDependencies): ChildGraph
          }
        }
        """,
      ),
      file.text,
    )
  }

  fun testParentInAnotherFile() {
    addDependencies()
    val parent =
      myFixture.addFileToProject(
        "test/AppGraph.kt",
        metroSource(
          """
          @DependencyGraph(AppScope::class)
          interface AppGraph : Marker {
            val childFactory: ChildGraph.Factory
            val unrelated: String
          }

          interface Marker
          """,
        ),
      )
    val file =
      configureGraphFile(
        """
        @GraphExtension(ChildScope::class)
        interface <caret>ChildGraph {
          @GraphExtension.Factory
          fun interface Factory {
            fun create(): ChildGraph
          }
        }
        """,
        fileName = "ChildGraph.kt",
      )
    myFixture.launchAction(intention())
    assertEquals(
      metroSource(
        """
        @DependencyGraph(AppScope::class)
        interface AppGraph : Marker, ChildGraphDependencies {
          val unrelated: String
        }

        interface Marker
        """,
      ),
      parent.text,
    )
    assertTrue(file.text.contains("fun create(@Includes dependencies: ChildGraphDependencies)"))
  }

  fun testContributedFactoryLosesItsContribution() {
    addDependencies()
    val file =
      configureGraphFile(
        """
        @DependencyGraph(AppScope::class)
        interface AppGraph

        @GraphExtension(ChildScope::class)
        interface <caret>ChildGraph {
          @ContributesTo(AppScope::class)
          @GraphExtension.Factory
          interface Factory {
            fun create(): ChildGraph
          }
        }
        """,
      )
    myFixture.checkPreviewAndLaunchAction(intention())
    assertEquals(
      expectedSource(
        """
        @DependencyGraph(AppScope::class)
        interface AppGraph : ChildGraphDependencies

        @DependencyGraph(ChildScope::class)
        interface ChildGraph {
          @DependencyGraph.Factory
          interface Factory {
            fun create(@Includes dependencies: ChildGraphDependencies): ChildGraph
          }
        }
        """,
      ),
      file.text,
    )
  }

  fun testContributedInterfaceAddsNoSupertype() {
    addDependencies(annotation = "@ContributesTo(AppScope::class)")
    val file =
      configureGraphFile(
        """
        @DependencyGraph(AppScope::class)
        interface AppGraph {
          val childFactory: ChildGraph.Factory
          val logger: Logger
        }

        @GraphExtension(ChildScope::class)
        interface <caret>ChildGraph {
          @GraphExtension.Factory
          fun interface Factory {
            fun create(): ChildGraph
          }
        }
        """,
      )
    myFixture.checkPreviewAndLaunchAction(intention())
    val text = file.text
    assertTrue(text, text.contains("interface AppGraph {\n  override val logger: Logger\n}"))
  }

  fun testOnlyParentsInTheContributionScopeCanOmitTheSupertype() {
    addDependencies(annotation = "@ContributesTo(AppScope::class)")
    val file =
      configureGraphFile(
        """
        @DependencyGraph(AppScope::class) interface AppGraph { val child: ChildGraph }
        @DependencyGraph interface OtherGraph { val child: ChildGraph }
        @GraphExtension interface <caret>ChildGraph
        """,
      )

    myFixture.checkPreviewAndLaunchAction(intention())
    assertTrue(file.text, "interface OtherGraph : ChildGraphDependencies" in file.text)
    assertFalse(file.text, "interface AppGraph : ChildGraphDependencies" in file.text)
  }

  fun testMatchingParentMembersGetOverride() {
    addDependencies(members = "val logger: Logger\n  fun clock(): Clock")
    val file =
      configureGraphFile(
        """
        class Clock

        @DependencyGraph(AppScope::class)
        interface AppGraph {
          val childFactory: ChildGraph.Factory
          val logger: Logger
          fun clock(): Clock
          fun clock(zone: String): Clock
          val clock: Clock
        }

        @GraphExtension(ChildScope::class)
        interface <caret>ChildGraph {
          @GraphExtension.Factory
          fun interface Factory {
            fun create(): ChildGraph
          }
        }
        """,
      )
    myFixture.checkPreviewAndLaunchAction(intention())
    val text = file.text
    assertTrue(
      text,
      text.contains(
        "interface AppGraph : ChildGraphDependencies {\n" +
          "  override val logger: Logger\n" +
          "  override fun clock(): Clock\n" +
          "  fun clock(zone: String): Clock\n" +
          "  val clock: Clock\n" +
          "}",
      ),
    )
  }

  fun testNestedExtensionUsesJoinedInterfaceName() {
    addDependencies(name = "AppGraphChildGraphDependencies")
    val file =
      configureGraphFile(
        """
        @DependencyGraph(AppScope::class)
        interface AppGraph {
          val child: ChildGraph

          @GraphExtension(ChildScope::class)
          interface <caret>ChildGraph {
            @GraphExtension.Factory
            fun interface Factory {
              fun create(): ChildGraph
            }
          }
        }
        """,
      )
    myFixture.checkPreviewAndLaunchAction(intention())
    assertEquals(
      expectedSource(
        """
        @DependencyGraph(AppScope::class)
        interface AppGraph : AppGraphChildGraphDependencies {
          @DependencyGraph(ChildScope::class)
          interface ChildGraph {
            @DependencyGraph.Factory
            fun interface Factory {
              fun create(@Includes dependencies: AppGraphChildGraphDependencies): ChildGraph
            }
          }
        }
        """,
      ),
      file.text,
    )
  }

  fun testParameterNameAvoidsExistingParameters() {
    addDependencies()
    val file =
      configureGraphFile(
        """
        @GraphExtension(ChildScope::class)
        interface <caret>ChildGraph {
          @GraphExtension.Factory
          fun interface Factory {
            fun create(@Provides dependencies: String): ChildGraph
          }
        }
        """,
      )
    myFixture.checkPreviewAndLaunchAction(intention())
    assertTrue(
      file.text,
      file.text.contains(
        "fun create(@Includes dependencies2: ChildGraphDependencies, @Provides dependencies: String)",
      ),
    )
  }

  fun testPositionalScopeAndOtherArgumentsArePreserved() {
    addDependencies()
    val file =
      configureGraphFile(
        """
        @BindingContainer object Bindings

        @GraphExtension(ChildScope::class, additionalScopes = [Unit::class], bindingContainers = [Bindings::class])
        interface <caret>ChildGraph {
          @GraphExtension.Factory
          fun interface Factory {
            fun create(): ChildGraph
          }
        }
        """,
      )
    myFixture.checkPreviewAndLaunchAction(intention())
    assertTrue(
      file.text,
      file.text.contains(
        "@DependencyGraph(ChildScope::class, additionalScopes = [Unit::class], " +
          "bindingContainers = [Bindings::class])\ninterface ChildGraph",
      ),
    )
  }

  fun testExplicitImportsAreAdded() {
    addDependencies()
    val file =
      myFixture.configureByText(
        "ChildGraph.kt",
        """
        package test

        import dev.zacsweers.metro.GraphExtension

        @GraphExtension
        interface <caret>ChildGraph
        """
          .trimIndent(),
      )
    myFixture.checkPreviewAndLaunchAction(intention())
    val text = file.text
    assertTrue(text, text.contains("import dev.zacsweers.metro.DependencyGraph\n"))
    assertTrue(text, text.contains("import dev.zacsweers.metro.Includes\n"))
    assertTrue(text, text.contains("@DependencyGraph\ninterface ChildGraph {"))
  }

  fun testGenericOverloadDoesNotOverrideADependency() {
    addDependencies(members = "fun logger(): Logger")
    val file =
      configureGraphFile(
        """
        @DependencyGraph interface AppGraph {
          val child: ChildGraph
          fun <T> logger(): T
        }

        @GraphExtension interface <caret>ChildGraph
        """,
      )
    myFixture.checkPreviewAndLaunchAction(intention())
    assertTrue(file.text, "fun <T> logger(): T" in file.text)
    assertFalse(file.text, "override fun <T> logger()" in file.text)
  }

  fun testNewFactoryEscapesKotlinKeywords() {
    addDependencies(name = "objectDependencies")
    val file = configureGraphFile("@GraphExtension interface <caret>`object`")
    myFixture.checkPreviewAndLaunchAction(intention())
    assertTrue(
      file.text,
      "fun create(@Includes dependencies: objectDependencies): `object`" in file.text,
    )
  }

  fun testNotOfferedForCustomFactoryWithArguments() {
    project.setMetroOptions("custom-graph-extension-factory" to "test/CustomFactory")
    addDependencies()
    configureGraphFile(
      """
      annotation class CustomFactory(val name: String)

      @GraphExtension interface <caret>ChildGraph {
        @CustomFactory("Child") fun interface Factory { fun create(): ChildGraph }
      }
      """,
    )
    assertUnavailable()
  }

  fun testNewFactoryPreservesImplicitCreatorInputs() {
    addDependencies()
    myFixture.addFileToProject(
      "app/AppGraph.kt",
      """
      package app
      import dev.zacsweers.metro.*
      import test.ChildGraph

      class Settings
      @DependencyGraph interface AppGraph {
        fun child(@Provides @Named("name") dependencies: String, @Includes settings: Settings): ChildGraph
      }
      """
        .trimIndent(),
    )
    val file = configureGraphFile("@GraphExtension interface <caret>ChildGraph")
    myFixture.launchAction(intention())
    assertTrue(file.text, "@Includes dependencies2: ChildGraphDependencies" in file.text)
    assertTrue(file.text, "@Provides @Named(name = \"name\") dependencies: String" in file.text)
    assertTrue(file.text, "@Includes settings: Settings" in file.text)
    assertTrue(file.text, "import app.Settings" in file.text)
  }

  fun testNotOfferedWhenParentsSupplyDifferentInputs() {
    addDependencies()
    configureGraphFile(
      """
      @DependencyGraph interface App { fun create(@Provides id: Int): ChildGraph }
      @DependencyGraph interface Other { fun create(@Provides name: String): ChildGraph }

      @GraphExtension interface <caret>ChildGraph
      """,
    )
    assertUnavailable()
  }

  fun testNotOfferedWhenFactoryInheritsItsCreator() {
    addDependencies()
    configureGraphFile(
      """
      interface Base<T> { fun create(): T }

      @GraphExtension interface <caret>ChildGraph {
        @GraphExtension.Factory interface Factory : Base<ChildGraph>
      }
      """,
    )
    assertUnavailable()
  }

  fun testNotOfferedWhenParentInheritsItsAccessor() {
    addDependencies()
    configureGraphFile(
      """
      interface ChildProvider<T> { val child: T }
      @DependencyGraph interface AppGraph : ChildProvider<ChildGraph>

      @GraphExtension interface <caret>ChildGraph
      """,
    )
    assertUnavailable()
  }

  fun testNotOfferedWithoutTheDependenciesInterface() {
    configureGraphFile(
      """
      @GraphExtension(ChildScope::class)
      interface <caret>ChildGraph
      """,
    )
    assertUnavailable()
  }

  fun testNotOfferedOnADependencyGraph() {
    addDependencies(name = "AppGraphDependencies")
    configureGraphFile(
      """
      @DependencyGraph(AppScope::class)
      interface <caret>AppGraph
      """,
    )
    assertUnavailable()
  }

  fun testNotOfferedOnTheFactory() {
    addDependencies()
    addDependencies(name = "ChildGraphFactoryDependencies")
    configureGraphFile(
      """
      @GraphExtension(ChildScope::class)
      interface ChildGraph {
        @GraphExtension.Factory
        fun interface <caret>Factory {
          fun create(): ChildGraph
        }
      }
      """,
    )
    assertUnavailable()
  }

  private fun addDependencies(
    name: String = "ChildGraphDependencies",
    annotation: String = "",
    members: String = "val logger: Logger",
  ) {
    myFixture.addFileToProject(
      "test/$name.kt",
      metroSource(
        """
        $annotation
        interface $name {
          $members
        }
        """,
      ),
    )
  }

  /** Wait for parent discovery before asking the highlighting pass for the intention. */
  private fun configureGraphFile(source: String, fileName: String = "Test.kt"): KtFile {
    val file = myFixture.configureMetroFile(TYPES + "\n\n" + source.trimIndent(), fileName)
    project.service<MetroResolutionService>().awaitIndex(file)
    return file
  }

  /** Matches the text that [configureGraphFile] writes for [source]. */
  private fun expectedSource(source: String): String {
    return metroSource(TYPES + "\n\n" + source.trimIndent())
  }

  private fun intention(): IntentionAction = myFixture.findSingleIntention(ACTION_NAME)

  private fun assertUnavailable() {
    assertEmpty(myFixture.filterAvailableIntentions(ACTION_NAME))
  }

  private companion object {
    const val ACTION_NAME = "Convert graph extension to standalone graph"

    const val TYPES = "abstract class ChildScope\n\nclass Logger"

    /** Matches the text that [configureMetroFile] writes for [source]. */
    fun metroSource(source: String): String {
      return "package test\n\nimport dev.zacsweers.metro.*\n\n${source.trimIndent()}\n"
    }
  }
}
