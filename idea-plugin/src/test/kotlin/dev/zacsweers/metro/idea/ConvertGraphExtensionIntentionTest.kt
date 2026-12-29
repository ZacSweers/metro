// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.idea

import com.intellij.application.options.CodeStyle
import com.intellij.codeInsight.intention.IntentionAction
import com.intellij.openapi.components.service
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import dev.zacsweers.metro.compiler.graph.reporting.GraphExtensionType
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
      convert(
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
      convert(
        """
        @DependencyGraph(AppScope::class)
        interface AppGraph {
          val child: ChildGraph
        }

        @GraphExtension(ChildScope::class)
        interface <caret>ChildGraph
        """,
      )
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
      convert(
        """
        @DependencyGraph(AppScope::class)
        interface AppGraph {
          val child: ChildGraph

          // Keep this note.
        }

        @Graph<caret>Extension(ChildScope::class)
        interface ChildGraph
        """,
      )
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
      convert(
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
    val text = file.text
    assertTrue(text, "interface AppGraph : ChildGraphDependencies" in text)
    assertFalse(text, "ChildGraph.Factory" in text)
    assertTrue(text, "fun createChild(@Includes dependencies: ChildGraphDependencies)" in text)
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
      convert(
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
    val text = file.text
    assertTrue(text, "interface AppGraph : ChildGraphDependencies" in text)
    assertFalse(text, "@ContributesTo" in text)
    assertTrue(text, "@DependencyGraph.Factory" in text)
  }

  fun testContributedInterfaceAddsNoSupertype() {
    addDependencies(annotation = "@ContributesTo(AppScope::class)")
    val file =
      convert(
        """
        @DependencyGraph(AppScope::class)
        interface AppGraph {
          val child: ChildGraph
          val logger: Logger
        }

        @GraphExtension(ChildScope::class)
        interface <caret>ChildGraph
        """,
      )
    val text = file.text
    assertTrue(text, text.contains("interface AppGraph {\n  override val logger: Logger\n}"))
  }

  fun testOnlyParentsInTheContributionScopeCanOmitTheSupertype() {
    addDependencies(annotation = "@ContributesTo(AppScope::class)")
    val file =
      convert(
        """
        @DependencyGraph(AppScope::class) interface AppGraph { val child: ChildGraph }
        @DependencyGraph interface OtherGraph { val child: ChildGraph }
        @GraphExtension interface <caret>ChildGraph
        """,
      )

    assertTrue(file.text, "interface OtherGraph : ChildGraphDependencies" in file.text)
    assertFalse(file.text, "interface AppGraph : ChildGraphDependencies" in file.text)
  }

  fun testNotOfferedWhenOnlyOneRootExcludesTheDependencyInterface() {
    addDependencies(annotation = "@ContributesTo(AppScope::class)")
    configureGraphFile(
      """
      @DependencyGraph interface First { val parent: Parent }
      @DependencyGraph(excludes = [ChildGraphDependencies::class])
      interface Second { val parent: Parent }

      @GraphExtension(AppScope::class) interface Parent { val child: ChildGraph }
      @GraphExtension interface <caret>ChildGraph
      """,
    )
    assertUnavailable()
  }

  fun testMatchingParentMembersGetOverride() {
    addDependencies(members = "val logger: Logger\n  fun clock(): Clock")
    val file =
      convert(
        """
        class Clock

        @DependencyGraph(AppScope::class)
        interface AppGraph {
          val child: ChildGraph
          val logger: Logger
          fun clock(): Clock
          fun clock(zone: String): Clock
          val clock: Clock
        }

        @GraphExtension(ChildScope::class)
        interface <caret>ChildGraph
        """,
      )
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

  fun testNotOfferedForAnInterfaceGeneratedForAnotherExtension() {
    addDependencies(extension = "Group.Child")
    configureGraphFile(
      """
      object Group { @GraphExtension interface Child }
      @GraphExtension interface <caret>GroupChild
      @DependencyGraph interface Parent { val child: GroupChild }
      """,
    )
    assertUnavailable()
  }

  fun testNotOfferedForAnUnrelatedHandwrittenInterface() {
    configureGraphFile(
      """
      interface ChildGraphDependencies
      @GraphExtension interface <caret>ChildGraph
      @DependencyGraph interface Parent { val child: ChildGraph }
      """,
    )
    assertUnavailable()
  }

  fun testNestedExtensionUsesJoinedInterfaceName() {
    addDependencies(extension = "AppGraph.ChildGraph")
    val file =
      convert(
        """
        @DependencyGraph(AppScope::class)
        interface AppGraph {
          val child: ChildGraph

          @GraphExtension(ChildScope::class)
          interface <caret>ChildGraph
        }
        """,
      )
    val text = file.text
    assertTrue(text, "interface AppGraph : AppGraphChildGraphDependencies" in text)
    assertTrue(text, "@Includes dependencies: AppGraphChildGraphDependencies" in text)
    assertFalse(text, "val child:" in text)
  }

  fun testParameterNameAvoidsExistingParameters() {
    addDependencies()
    val file =
      convert(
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
      convert(
        """
        @BindingContainer object Bindings

        @GraphExtension(ChildScope::class, additionalScopes = [Unit::class], bindingContainers = [Bindings::class])
        interface <caret>ChildGraph
        """,
      )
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

  fun testGenericExtensionNeedsConcreteFactoryArguments() {
    addDependencies()
    configureGraphFile(
      """
      @DependencyGraph interface Parent<T> { val child: ChildGraph<T> }
      @GraphExtension interface <caret>ChildGraph<T> { val logger: Logger }
      """,
    )
    assertUnavailable()
  }

  fun testGenericOverloadDoesNotOverrideADependency() {
    addDependencies(members = "fun logger(): Logger")
    val file =
      convert(
        """
        @DependencyGraph interface AppGraph {
          val child: ChildGraph
          fun <T> logger(): T
        }

        @GraphExtension interface <caret>ChildGraph
        """,
      )
    assertTrue(file.text, "fun <T> logger(): T" in file.text)
    assertFalse(file.text, "override fun <T> logger()" in file.text)
  }

  fun testNewFactoryEscapesKotlinKeywords() {
    addDependencies(extension = "object")
    val file = convert("@GraphExtension interface <caret>`object`")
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

  fun testNotOfferedWhenAProviderWouldImplementTheDependency() {
    addDependencies(members = "fun logger(): Logger")
    configureGraphFile(
      """
      @DependencyGraph(AppScope::class) interface AppGraph {
        val child: ChildGraph
        @Provides @SingleIn(AppScope::class) fun logger(): Logger = Logger()
      }
      @GraphExtension interface <caret>ChildGraph
      """,
    )
    assertUnavailable()
  }

  fun testNotOfferedWhenAnAccessorHasADifferentKey() {
    addDependencies()
    configureGraphFile(
      """
      @DependencyGraph interface AppGraph {
        val child: ChildGraph
        val logger: String
      }
      @GraphExtension interface <caret>ChildGraph
      """,
    )
    assertUnavailable()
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
    configureGraphFile("@GraphExtension interface <caret>ChildGraph")
    assertUnavailable()
  }

  fun testNotOfferedOnADependencyGraph() {
    addDependencies(extension = "AppGraph")
    configureGraphFile("@DependencyGraph interface <caret>AppGraph")
    assertUnavailable()
  }

  fun testNotOfferedOnTheFactory() {
    addDependencies()
    addDependencies(extension = "ChildGraph.Factory")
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
    extension: String = "ChildGraph",
    annotation: String = "",
    members: String = "val logger: Logger",
  ) {
    val name = GraphExtensionType("test/$extension").interfaceName
    myFixture.addFileToProject(
      "test/$name.kt",
      metroSource(
        """
        /** Bindings that `test.$extension` takes from its parent graphs. */
        $annotation
        interface $name {
          $members
        }
        """,
      ),
    )
  }

  private fun convert(source: String): KtFile {
    val file = configureGraphFile(source)
    myFixture.checkPreviewAndLaunchAction(intention())
    return file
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
  }
}
