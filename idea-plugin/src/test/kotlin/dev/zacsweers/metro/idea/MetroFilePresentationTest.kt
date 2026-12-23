// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.idea

import com.intellij.openapi.command.WriteCommandAction
import com.intellij.openapi.components.service
import com.intellij.openapi.editor.Document
import com.intellij.openapi.util.Disposer
import com.intellij.psi.PsiDocumentManager
import com.intellij.testFramework.PlatformTestUtil
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import dev.zacsweers.metro.idea.index.MetroResolutionService
import dev.zacsweers.metro.idea.model.GraphPath
import java.util.concurrent.CompletableFuture
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.jetbrains.kotlin.psi.KtFile
import org.jetbrains.kotlin.psi.KtNamedDeclaration

/** Focused publication and anchor-maintenance coverage for file presentation bundles. */
class MetroFilePresentationTest : BasePlatformTestCase() {

  override fun setUp() {
    super.setUp()
    project.enableImmediateAutomaticRefresh(testRootDisposable)
    project.setMetroOptions()
    module.addMetroRuntimeLibrary()
    val service = project.service<MetroResolutionService>()
    MetroSettings.getInstance(project).state.automaticallyRefreshGraphData = true
    service.settingsChanged()
    awaitCoordinator(service)
    service.resetGraphBrowserActivation()
  }

  fun testConsumerSelectionRetainsAnInheritedUniformDependency() {
    assertInheritedConsumerSelection(
      """
      class Dependency @Inject constructor()

      interface Base<T> {
        @Provides fun provideValue(value: Dependency): T = error("unused")
      }

      @DependencyGraph interface FirstGraph : Base<String>
      @DependencyGraph interface SecondGraph : Base<Int>
      """,
      selected = true,
    )
  }

  fun testConsumerSelectionRejectsDifferentInheritedKeys() {
    assertInheritedConsumerSelection(
      """
      interface Base<T> {
        @Provides fun provideText(value: T): String = value.toString()
      }

      @DependencyGraph interface FirstGraph : Base<Int> {
        @Provides fun provideInt(): Int = 1
      }

      @DependencyGraph interface SecondGraph : Base<Boolean> {
        @Provides fun provideBoolean(): Boolean = true
      }
      """,
      selected = false,
    )
  }

  fun testConsumerSelectionRejectsDifferentBindingsForTheSameInheritedKey() {
    assertInheritedConsumerSelection(
      """
      interface Service
      class FirstService @Inject constructor() : Service
      class SecondService @Inject constructor() : Service

      interface Base<T> {
        @Provides fun provideValue(value: Service): T = error("unused")
      }

      @DependencyGraph interface FirstGraph : Base<String> {
        @Binds fun bindService(first: FirstService): Service
      }

      @DependencyGraph interface SecondGraph : Base<Int> {
        @Binds fun bindService(second: SecondService): Service
      }
      """,
      selected = false,
    )
  }

  /** Both query paths must make the same choice for a parameter inherited by two graphs. */
  private fun assertInheritedConsumerSelection(source: String, selected: Boolean) {
    val file = myFixture.configureMetroFile(source)
    val index = project.service<MetroResolutionService>().awaitIndex(file)
    val parameter = file.declarationsIncludingNested().parameter("value")
    val consumers = index.consumerEntriesAt(parameter)
    assertEquals(2, consumers.size)
    val expected = if (selected) consumers.first() else null
    val presentation = checkNotNull(file.awaitMetroPresentation().declaration(parameter))
    assertSame(expected, index.consumerEntryAt(parameter))
    assertSame(expected, presentation.inlayConsumer)
  }

  fun testGraphPresentationKeepsEveryPathForMissingOrAmbiguousPins() {
    val file =
      myFixture.configureMetroFile(
        """
        @GraphExtension interface Leaf
        @GraphExtension interface Left { val leaf: Leaf }
        @GraphExtension interface Right { val leaf: Leaf }
        @DependencyGraph interface Root {
          val left: Left
          val right: Right
        }
        @DependencyGraph interface Other
        """,
      )
    val index = project.service<MetroResolutionService>().awaitIndex(file)
    val leaf = file.declarationsIncludingNested().klass("Leaf")
    val presentation = checkNotNull(file.awaitMetroPresentation().declaration(leaf)?.graph)
    val rows = presentation.contexts
    assertEquals(2, rows.size)

    fun path(name: String) =
      index.contextsFor(index.graphs.single { it.name == name }).single().path

    for (pin in listOf(null, path("Other"), path("Root"))) {
      val pinned = presentation.pinnedContext(pin)
      assertNull(pinned)
      assertSame(rows, presentation.contextsFor(pinned))
    }

    val left = rows.single { it.context.chain[1].name == "Left" }
    val pinned = presentation.pinnedContext(path("Left"))
    assertSame(left, pinned)
    assertEquals(listOf(left), presentation.contextsFor(pinned))

    myFixture.doHighlighting()
    val firstParent = rows.first().context.chain[1].name
    val tooltips =
      myFixture
        .findAllGutters()
        .filter { it.icon === MetroIcons.CONTRIBUTED }
        .mapNotNull { it.tooltipText }
    assertTrue(tooltips.toString(), "Metro graph contributions · extends $firstParent" in tooltips)
  }

  fun testGraphPresentationPinsDistinctDynamicCalls() {
    val file =
      myFixture.configureMetroFile(
        """
        @BindingContainer object First
        @BindingContainer object Second
        @DependencyGraph interface Root
        val first = createDynamicGraph<Root>(First)
        val second = createDynamicGraph<Root>(Second)
        """,
      )
    project.service<MetroResolutionService>().awaitIndex(file)
    val root = file.declarationsIncludingNested().klass("Root")
    val presentation = checkNotNull(file.awaitMetroPresentation().declaration(root)?.graph)
    assertEquals(3, presentation.contexts.size)

    for (row in presentation.contexts) {
      val pinned = presentation.pinnedContext(row.context.path)
      assertEquals(listOf(row), presentation.contextsFor(pinned))
    }
  }

  fun testPresentationReverseUsageRetainsNegativePinnedContextAnswers() {
    val file =
      myFixture.configureMetroFile(
        """
        abstract class OtherScope

        interface Repo

        @Inject
        @ContributesBinding(AppScope::class)
        class AppRepo : Repo

        @Inject
        @ContributesBinding(OtherScope::class)
        class OtherRepo : Repo

        @Inject class Consumer(val repo: Repo)

        @DependencyGraph(AppScope::class)
        interface AppGraph {
          val consumer: Consumer
        }

        @DependencyGraph(OtherScope::class)
        interface OtherGraph {
          val consumer: Consumer
        }
        """,
      )
    val service = project.service<MetroResolutionService>()
    val index = service.awaitIndex(file)
    val declarations = file.declarationsIncludingNested()
    val presentation =
      checkNotNull(file.awaitMetroPresentation().declaration(declarations.klass("AppRepo")))
    val reverseUsage = checkNotNull(presentation.reverseUsage)
    val contexts =
      index.graphs.associate { graph -> graph.name to index.contextsFor(graph).single().path }

    fun consumerNames(path: GraphPath?): List<String?> {
      return reverseUsage.consumersFor(path).map { consumer ->
        (consumer.pointer.element as? KtNamedDeclaration)?.name
      }
    }

    assertEquals(listOf("repo"), consumerNames(null))
    assertEquals(listOf("repo"), consumerNames(contexts.getValue("AppGraph")))
    assertTrue(consumerNames(contexts.getValue("OtherGraph")).isEmpty())
  }

  fun testPresentationAnchorsFollowBodyEditsAndReorderingUntilManualRefresh() {
    val file =
      myFixture.configureMetroFile(
        """
        @Inject
        class First {
          fun label(): String = "before"
        }

        @Inject class Second
        """,
      )
    val service = project.service<MetroResolutionService>()
    val initialIndex = service.awaitIndex(file)
    val initialBundle = file.awaitMetroPresentation()
    val initialDeclarations = file.declarationsIncludingNested()
    val firstPresentation =
      checkNotNull(initialBundle.declaration(initialDeclarations.klass("First")))
    val secondPresentation =
      checkNotNull(initialBundle.declaration(initialDeclarations.klass("Second")))
    val settings = MetroSettings.getInstance(project).state
    settings.automaticallyRefreshGraphData = false
    service.settingsChanged()

    try {
      file.updateDocument { document ->
        val valueStart = document.text.indexOf("\"before\"")
        document.replaceString(valueStart, valueStart + "\"before\"".length, "\"after value\"")
        val firstStart = document.text.indexOf("@Inject\nclass First")
        document.insertString(firstStart, "// shifted anchor\n")
      }
      val bodyEdited = file.awaitMetroPresentation()
      val bodyEditedDeclarations = file.declarationsIncludingNested()
      assertTrue(bodyEdited.sharesSemanticData(initialBundle))
      assertSame(
        firstPresentation,
        bodyEdited.declaration(bodyEditedDeclarations.klass("First")),
      )
      assertSame(
        secondPresentation,
        bodyEdited.declaration(bodyEditedDeclarations.klass("Second")),
      )

      file.updateDocument { document ->
        val firstStart = document.text.indexOf("// shifted anchor")
        val secondStart = document.text.indexOf("@Inject class Second")
        val firstBlock = document.text.substring(firstStart, secondStart).trim()
        val secondBlock = document.text.substring(secondStart).trim()
        document.replaceString(
          firstStart,
          document.textLength,
          "$secondBlock\n\n$firstBlock",
        )
      }
      val reordered = file.awaitMetroPresentation()
      val reorderedDeclarations = file.declarationsIncludingNested()
      assertTrue(reordered.sharesSemanticData(initialBundle))
      val reorderedFirst = reordered.declaration(reorderedDeclarations.klass("First"))
      val reorderedSecond = reordered.declaration(reorderedDeclarations.klass("Second"))
      assertTrue(
        "Reordering must not attach Second's presentation to First",
        reorderedFirst == null || reorderedFirst === firstPresentation,
      )
      assertTrue(
        "Reordering must not attach First's presentation to Second",
        reorderedSecond == null || reorderedSecond === secondPresentation,
      )

      file.updateDocument { document ->
        document.insertString(document.textLength, "\n\n@Inject class AddedLater")
      }
      val frozen = file.awaitMetroPresentation()
      val added = file.declarationsIncludingNested().klass("AddedLater")
      assertTrue(frozen.sharesSemanticData(initialBundle))
      assertNull(frozen.declaration(added))
      assertSame(initialIndex, service.presentationIndex(file))

      val refreshed = CompletableFuture<Unit>()
      service.addIndexListener(testRootDisposable) {
        val addedPublished =
          service.presentationIndex(file).bindings.any { binding ->
            binding.implementationName == "AddedLater"
          }
        if (!service.isManualGraphDataRefreshRequired && addedPublished) {
          refreshed.complete(Unit)
        }
      }
      service.refreshGraphData()
      PlatformTestUtil.waitForFuture(refreshed, 30_000)

      val refreshedBundle = file.awaitMetroPresentation()
      assertFalse(refreshedBundle.sharesSemanticData(initialBundle))
      assertNotNull(refreshedBundle.declaration(added))
    } finally {
      settings.automaticallyRefreshGraphData = true
      service.settingsChanged()
      awaitCoordinator(service)
    }
  }

  fun testColdPresentationAnchorsRejectEqualLengthReplacementAndDeletion() {
    val file =
      myFixture.configureMetroFile(
        """
        @Inject class Original

        @Inject class Removed

        @Inject class Stable
        """,
      )
    val service = project.service<MetroResolutionService>()
    val initialIndex = service.awaitIndex(file)
    val settings = MetroSettings.getInstance(project).state
    settings.automaticallyRefreshGraphData = false
    service.settingsChanged()
    awaitCoordinator(service)

    try {
      // Build the first presentation from frozen semantics after its source declarations change.
      file.updateDocument { document ->
        val originalStart = document.text.indexOf("Original")
        document.replaceString(
          originalStart,
          originalStart + "Original".length,
          "Replaced",
        )
        val removedStart = document.text.indexOf("@Inject class Removed")
        val removedEnd = removedStart + "@Inject class Removed\n\n".length
        document.deleteString(removedStart, removedEnd)
      }

      val updated = file.awaitMetroPresentation()
      val currentDeclarations = file.declarationsIncludingNested()
      val replaced = currentDeclarations.klass("Replaced")
      val stable = currentDeclarations.klass("Stable")

      assertSame(initialIndex.generationToken, updated.generationToken)
      assertNull(updated.declaration(replaced))
      val stablePresentation = updated.declaration(stable)
      if (stablePresentation != null) {
        assertEquals(
          listOf("Stable"),
          stablePresentation.bindingEntries.mapNotNull { it.implementationName }.distinct(),
        )
      }
    } finally {
      settings.automaticallyRefreshGraphData = true
      service.settingsChanged()
      awaitCoordinator(service)
    }
  }

  fun testWarmPresentationBundleReadsDoNotQueueWork() {
    val file = myFixture.configureMetroFile("@Inject class Target")
    val service = project.service<MetroResolutionService>()
    service.awaitIndex(file)
    val bundle = file.awaitMetroPresentation()
    val target = file.declarationsIncludingNested().klass("Target")
    awaitCoordinator(service)

    val before = service.acceptedEventCount()
    repeat(8) { assertSame(bundle, service.presentationBundle(target)) }
    assertEquals(before, service.acceptedEventCount())
  }

  fun testRepeatedPresentationRequestsReuseCurrentAnchors() {
    val file = myFixture.configureMetroFile("@Inject class Target")
    val service = project.service<MetroResolutionService>()
    service.awaitIndex(file)
    val initialBundle = file.awaitMetroPresentation()
    val initialPresentation =
      checkNotNull(initialBundle.declaration(file.declarationsIncludingNested().klass("Target")))
    val settings = MetroSettings.getInstance(project).state
    settings.automaticallyRefreshGraphData = false
    service.settingsChanged()
    awaitCoordinator(service)

    try {
      file.updateDocument { document -> document.insertString(0, "// offset\n") }
      val target = file.declarationsIncludingNested().klass("Target")
      assertNull(initialBundle.declaration(target))
      repeat(8) {
        val requested = checkNotNull(service.presentationBundle(target))
        assertTrue(requested.sharesSemanticData(initialBundle))
      }

      val updated = file.awaitMetroPresentation()
      assertSame(initialPresentation, updated.declaration(target))
      repeat(8) { assertSame(updated, service.presentationBundle(target)) }
      awaitCoordinator(service)
      assertSame(updated, file.awaitMetroPresentation())
    } finally {
      settings.automaticallyRefreshGraphData = true
      service.settingsChanged()
      awaitCoordinator(service)
    }
  }

  fun testPresentationAnchorsFollowTheLatestOfRepeatedEdits() {
    val file = myFixture.configureMetroFile("@Inject class Target")
    val service = project.service<MetroResolutionService>()
    service.awaitIndex(file)
    val initialBundle = file.awaitMetroPresentation()
    val initialPresentation =
      checkNotNull(initialBundle.declaration(file.declarationsIncludingNested().klass("Target")))
    val settings = MetroSettings.getInstance(project).state
    settings.automaticallyRefreshGraphData = false
    service.settingsChanged()
    awaitCoordinator(service)

    try {
      repeat(8) { edit ->
        file.updateDocument { document -> document.insertString(0, "// edit $edit\n") }
        val target = file.declarationsIncludingNested().klass("Target")
        val requested = checkNotNull(service.presentationBundle(target))
        assertTrue(requested.sharesSemanticData(initialBundle))
      }

      val updated = file.awaitMetroPresentation()
      val target = file.declarationsIncludingNested().klass("Target")
      assertTrue(updated.anchorsAreCurrent(file.modificationStamp))
      assertTrue(updated.sharesSemanticData(initialBundle))
      assertSame(initialPresentation, updated.declaration(target))
    } finally {
      settings.automaticallyRefreshGraphData = true
      service.settingsChanged()
      awaitCoordinator(service)
    }
  }

  fun testDisposalDiscardsQueuedPresentationAnchorRequests() {
    val file = myFixture.configureMetroFile("@Inject class Target")
    val executor = Executors.newSingleThreadExecutor()
    val dispatcher = executor.asCoroutineDispatcher()
    val serviceScope = CoroutineScope(SupervisorJob() + dispatcher)
    val service = MetroResolutionService(project, serviceScope)
    val settings = MetroSettings.getInstance(project).state
    val projectService = project.service<MetroResolutionService>()
    val paused = CompletableFuture<Unit>()
    val release = CountDownLatch(1)

    val cleanup = Disposer.newDisposable()
    Disposer.register(cleanup, service)
    try {
      service.awaitIndex(file)
      val initialBundle = file.awaitMetroPresentation(service)
      settings.automaticallyRefreshGraphData = false
      service.settingsChanged()
      projectService.settingsChanged()
      awaitCoordinator(service)
      awaitCoordinator(projectService)

      // Hold the service's executor so its next ordinary presentation request remains queued.
      executor.submit {
        paused.complete(Unit)
        release.await()
      }
      PlatformTestUtil.waitForFuture(paused, 30_000)
      file.updateDocument { document -> document.insertString(0, "// dispose\n") }
      val target = file.declarationsIncludingNested().klass("Target")
      assertSame(initialBundle, service.presentationBundle(target))

      Disposer.dispose(service)
      release.countDown()
      // JUnit 3 discovers zero-argument void functions generated for empty Runnable lambdas.
      val drained = CompletableFuture.supplyAsync({ Unit }, executor)
      PlatformTestUtil.waitForFuture(drained, 30_000)

      assertNull(service.presentationBundle(target))
    } finally {
      release.countDown()
      Disposer.dispose(cleanup)
      serviceScope.cancel()
      dispatcher.close()
      settings.automaticallyRefreshGraphData = true
      projectService.settingsChanged()
      awaitCoordinator(projectService)
    }
  }

  private fun KtFile.updateDocument(update: (Document) -> Unit) {
    val document = checkNotNull(PsiDocumentManager.getInstance(project).getDocument(this))
    WriteCommandAction.runWriteCommandAction(project) { update(document) }
    PsiDocumentManager.getInstance(project).commitAllDocuments()
  }

  /** Keeps the EDT available while pending project changes wait for smart-mode reads. */
  private fun awaitCoordinator(service: MetroResolutionService) {
    val completion = CompletableFuture.supplyAsync {
      runBlocking { withTimeout(30_000) { service.awaitCoordinatorBarrier() } }
    }
    PlatformTestUtil.waitForFuture(completion, 30_000)
  }
}
