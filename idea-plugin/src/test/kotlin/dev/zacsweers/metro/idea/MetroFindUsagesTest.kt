// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.idea

import com.intellij.find.findUsages.FindUsagesOptions
import com.intellij.openapi.command.WriteCommandAction
import com.intellij.openapi.components.service
import com.intellij.openapi.progress.EmptyProgressIndicator
import com.intellij.openapi.progress.ProgressManager
import com.intellij.psi.PsiDocumentManager
import com.intellij.psi.PsiElement
import com.intellij.psi.search.GlobalSearchScope
import com.intellij.psi.search.LocalSearchScope
import com.intellij.psi.search.SearchRequestCollector
import com.intellij.psi.search.SearchScope
import com.intellij.psi.search.SearchSession
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.testFramework.DumbModeTestUtils
import com.intellij.testFramework.PlatformTestUtil
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import com.intellij.testFramework.runInEdtAndWait
import com.intellij.usageView.UsageInfo
import com.intellij.usages.Usage
import com.intellij.usages.impl.rules.UsageWithType
import com.intellij.usages.rules.PsiElementUsage
import com.intellij.util.Processor
import dev.zacsweers.metro.idea.index.AutomaticRefreshWindow
import dev.zacsweers.metro.idea.index.MetroResolutionService
import dev.zacsweers.metro.idea.navigation.metroEditorTargets
import dev.zacsweers.metro.idea.usages.MetroFindUsagesHandlerFactory
import dev.zacsweers.metro.idea.usages.MetroUsageRelationship
import dev.zacsweers.metro.idea.usages.MetroUsageSearcher
import dev.zacsweers.metro.idea.usages.MetroUsageTypeCache
import dev.zacsweers.metro.idea.usages.collectMetroUsages
import dev.zacsweers.metro.idea.usages.collectMetroUsagesInReadAction
import java.util.concurrent.CompletableFuture
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.jetbrains.kotlin.psi.KtDeclaration
import org.jetbrains.kotlin.psi.KtFile
import org.jetbrains.kotlin.psi.KtNamedDeclaration
import org.jetbrains.kotlin.psi.KtParameter

class MetroFindUsagesTest : BasePlatformTestCase() {

  override fun setUp() {
    super.setUp()
    project.enableImmediateAutomaticRefresh(testRootDisposable)
    project.setMetroOptions()
    module.addMetroRuntimeLibrary()
    project.service<GraphContextPinService>().clear()
  }

  override fun tearDown() {
    try {
      project.service<GraphContextPinService>().clear()
    } finally {
      super.tearDown()
    }
  }

  fun testProviderAndConsumerRelationshipsAreBidirectional() {
    val file =
      myFixture.configureMetroFile(
        """
        class Dependency
        interface Service

        @Inject
        class Consumer(
          val dependency: Dependency,
          val service: Service,
        )

        @DependencyGraph
        interface AppGraph {
          val consumer: Consumer
          val dependency: Dependency

          @Provides fun provideDependency(): Dependency = Dependency()
          @Provides fun provideService(dependency: Dependency): Service = object : Service {}
        }
        """,
      )
    project.service<MetroResolutionService>().awaitIndex(file)
    val declarations = file.declarationsIncludingNested()
    val provideDependency = declarations.function("provideDependency")

    assertEquals(
      setOf(
        FoundUsage("Consumer.dependency", "Injected at"),
        FoundUsage("AppGraph.dependency", "Injected at"),
        FoundUsage("provideService.dependency", "Injected at"),
      ),
      metroUsages(provideDependency).toSet(),
    )

    val serviceParameter =
      declarations.filterIsInstance<KtParameter>().single {
        it.name == "service" && it.ownerName() == "Consumer"
      }
    assertEquals(
      listOf(FoundUsage("AppGraph.provideService", "Provided by")),
      metroUsages(serviceParameter),
    )
  }

  fun testFindUsagesCapabilityCheckUsesDefaultMetroSyntaxOnEdt() {
    val file =
      myFixture.configureByText(
        "Capability.kt",
        """
        import dev.zacsweers.metro.Inject

        @Deprecated("test")
        class Annotated {
          fun deprecatedMember() = Unit
        }

        @Inject
        class MetroAnnotated {
          fun metroMember() = Unit
        }

        fun plain() = Unit
        """
          .trimIndent(),
      )
    project.clearMetroOptions()
    val declarations = (file as KtFile).declarationsIncludingNested()
    val factory = MetroFindUsagesHandlerFactory()

    runInEdtAndWait {
      assertFalse(factory.canFindUsages(declarations.function("deprecatedMember")))
      assertTrue(factory.canFindUsages(declarations.function("metroMember")))
      assertFalse(factory.canFindUsages(declarations.function("plain")))
    }
  }

  fun testFindUsagesCapabilityCheckUsesCachedCustomMetroSyntaxOnEdt() {
    project.setMetroOptions("custom-inject" to "test/CustomInject")
    val file =
      myFixture.configureByText(
        "CustomCapability.kt",
        """
        package test

        annotation class CustomInject

        @CustomInject
        class CustomAnnotated {
          fun customMember() = Unit
        }
        """
          .trimIndent(),
      ) as KtFile
    val customMember = file.declarationsIncludingNested().function("customMember")
    project.service<MetroIdeProjectService>().state(customMember)
    val factory = MetroFindUsagesHandlerFactory()

    runInEdtAndWait {
      assertTrue(factory.canFindUsages(customMember))
    }
  }

  fun testBindsAndMultibindingDeclarationsFindAggregateConsumers() {
    val file =
      myFixture.configureMetroFile(
        """
        interface Service
        @Inject class ServiceImpl : Service

        interface Bindings {
          @Binds fun bindService(impl: ServiceImpl): Service
        }

        interface Plugin
        @Inject
        @ContributesIntoSet(AppScope::class)
        class DebugPlugin : Plugin

        @DependencyGraph(AppScope::class, bindingContainers = [Bindings::class])
        interface AppGraph {
          val service: Service
          val plugins: Set<Plugin>
        }
        """,
      )
    project.service<MetroResolutionService>().awaitIndex(file)
    val declarations = file.declarationsIncludingNested()

    assertEquals(
      listOf(FoundUsage("AppGraph.service", "Injected at")),
      metroUsages(declarations.function("bindService")),
    )
    assertEquals(
      listOf(FoundUsage("AppGraph.plugins", "Injected at")),
      metroUsages(declarations.klass("DebugPlugin")),
    )
  }

  fun testFunctionContributionFindsSetConsumersAndInjectedInputs() {
    project.setMetroOptions(
      "enable-top-level-function-injection" to "true",
      "contributes-as-inject" to "true",
    )
    val file =
      myFixture.configureMetroFile(
        """
        @Inject class NoteApi
        class Sender(val dependency: NoteApi)

        @ContributesIntoSet(AppScope::class)
        fun notesSender(api: NoteApi): Sender = Sender(api)

        @DependencyGraph(AppScope::class)
        interface AppGraph {
          val senders: Set<Sender>
        }
        """,
      )
    project.service<MetroResolutionService>().awaitIndex(file)
    val declarations = file.declarationsIncludingNested()
    val function = declarations.function("notesSender")
    assertTrue(MetroFindUsagesHandlerFactory().canFindUsages(function))
    assertEquals(listOf(FoundUsage("AppGraph.senders", "Injected at")), metroUsages(function))
    assertEquals(
      listOf(FoundUsage("notesSender", "Provided by")),
      metroUsages(declarations.property("senders")),
    )
    assertEquals(
      listOf(FoundUsage("NoteApi", "Provided by")),
      metroUsages(declarations.parameter("api")),
    )
  }

  fun testFunctionContributionMapNavigatesToSourceFunction() {
    project.setMetroOptions("enable-top-level-function-injection" to "true")
    val file =
      myFixture.configureMetroFile(
        """
        @Inject
        @ContributesIntoMap(AppScope::class)
        @StringKey("notes")
        fun notesSender(): String = "notes"

        @DependencyGraph(AppScope::class)
        interface AppGraph {
          val senders: Map<String, String>
        }
        """,
      )
    val index = project.service<MetroResolutionService>().awaitIndex(file)
    val declarations = file.declarationsIncludingNested()
    val accessor = declarations.property("senders")
    val targets = metroEditorTargets(index, file, accessor.textOffset, null)
    assertEquals(
      declarations.function("notesSender"),
      targets.navigation.single().bindings.single().pointer.element,
    )
  }

  fun testFunctionContributionFromCompiledLibrary() {
    module.withMetroLibFixtureLibrary {
      val file =
        myFixture.configureMetroFile(
          """
          import libtest.FunctionScope
          import libtest.Sender

          @DependencyGraph(FunctionScope::class)
          interface AppGraph {
            val senders: Set<Sender<*>>
          }
          """,
        )
      val index = project.service<MetroResolutionService>().awaitIndex(file)
      val accessor = file.declarationsIncludingNested().property("senders")
      val consumer = checkNotNull(index.consumerEntryAt(accessor))
      val binding = index.resolveConsumer(consumer).uniformBindings.orEmpty().single()
      assertEquals(
        "libtest/NotesSender|libtest/FunctionScope",
        binding.multibindingContribution?.elementId,
      )
    }
  }

  fun testPinnedGraphFiltersRelationshipsAndClearingRestoresTheirUnion() {
    val file =
      myFixture.configureMetroFile(
        """
        @Inject class Service

        @DependencyGraph
        interface FirstGraph {
          val service: Service
        }

        @DependencyGraph
        interface SecondGraph {
          val service: Service
        }
        """,
      )
    project.service<MetroResolutionService>().awaitIndex(file)
    val declarations = file.declarationsIncludingNested()
    val service = declarations.klass("Service")

    assertEquals(
      setOf(
        FoundUsage("FirstGraph.service", "Injected at"),
        FoundUsage("SecondGraph.service", "Injected at"),
      ),
      metroUsages(service).toSet(),
    )

    val index = project.service<MetroResolutionService>().awaitIndex(file)
    val firstGraph = index.graphs.single { it.name == "FirstGraph" }
    project.service<GraphContextPinService>().pin(index.contextsFor(firstGraph).single().path)
    assertEquals(
      listOf(FoundUsage("FirstGraph.service", "Injected at")),
      metroUsages(service),
    )

    project.service<GraphContextPinService>().clear()
    assertEquals(2, metroUsages(service).size)
  }

  fun testKotlinUsagesAreMergedIntoTheMetroUsageGroup() {
    val file =
      myFixture.configureMetroFile(
        """
        @Inject class <caret>ServiceImpl
        @Inject class Consumer(val service: ServiceImpl)
        """,
      )
    project.service<MetroResolutionService>().awaitIndex(file)
    val service = file.declarationsIncludingNested().klass("ServiceImpl")

    val usageTree = myFixture.getUsageViewTreeTextRepresentation(service)

    assertTrue(usageTree, "Injected at" in usageTree)
    assertEquals(
      usageTree,
      1,
      Regex("service: ServiceImpl").findAll(usageTree).count(),
    )
  }

  fun testMergedUsageLabelExpiresWhenTheInjectionSiteDisappears() {
    val resolution = useManualRefresh()
    val file = configureInjectedService()
    resolution.awaitIndex(file)
    val declarations = file.declarationsIncludingNested()
    val target = declarations.klass("Service")
    val parameter = declarations.parameter("service")
    val originalRange = parameter.textRange
    val cache = project.service<MetroUsageTypeCache>()

    metroUsages(target)
    assertEquals(MetroUsageRelationship.INJECTED_AT, cache.relationship(target, parameter))

    // Keep the original ranges so the old cache key still matches.
    val document = myFixture.editor.document
    val annotation = "@Inject"
    val start = document.text.indexOf("$annotation class Consumer")
    WriteCommandAction.runWriteCommandAction(project) {
      document.replaceString(start, start + annotation.length, " ".repeat(annotation.length))
    }
    PsiDocumentManager.getInstance(project).commitAllDocuments()

    val editedParameter = file.declarationsIncludingNested().parameter("service")
    assertEquals(originalRange, editedParameter.textRange)
    assertNull(cache.relationship(target, editedParameter))
  }

  fun testMergedUsageLabelsIgnoreLatePublicationAfterIndexRefresh() {
    val file = configureSharedService()
    val declarations = file.declarationsIncludingNested()
    val target = declarations.klass("Service")
    val first = declarations.property("firstService")
    val second = declarations.property("secondService")
    val cache = project.service<MetroUsageTypeCache>()
    val options = searchOptions()
    options.searchScope = LocalSearchScope(declarations.klass("FirstGraph"))

    val old =
      checkNotNull(collectMetroUsagesInReadAction(target, options, cache.beginSearch()).cacheEntry)
    cache.replace(old)
    assertEquals(MetroUsageRelationship.INJECTED_AT, cache.relationship(target, first))

    val service = project.service<MetroResolutionService>()
    service.refreshGraphData()
    service.awaitIndex(file)
    assertNull(cache.relationship(target, first))

    // Publishing the old search again should leave only the new group.
    metroUsages(target, LocalSearchScope(declarations.klass("SecondGraph")))
    cache.replace(old)
    assertNull(cache.relationship(target, first))
    assertEquals(MetroUsageRelationship.INJECTED_AT, cache.relationship(target, second))
  }

  fun testMergedUsageLabelsIgnoreLatePublicationFromAnotherScope() {
    val file = configureSharedService()
    val declarations = file.declarationsIncludingNested()
    val target = declarations.klass("Service")
    val first = declarations.property("firstService")
    val second = declarations.property("secondService")
    val cache = project.service<MetroUsageTypeCache>()
    val options = searchOptions()
    options.searchScope = LocalSearchScope(declarations.klass("FirstGraph"))

    // Delay the first search's publication without editing PSI or refreshing the index.
    val old = collectMetroUsagesInReadAction(target, options, cache.beginSearch())
    metroUsages(target, LocalSearchScope(declarations.klass("SecondGraph")))
    assertEquals(MetroUsageRelationship.INJECTED_AT, cache.relationship(target, second))

    // The custom searcher reuses the result prepared by the handler.
    val reused = runBlocking { collectMetroUsages(target, options) }
    assertSame(old.usages, reused)
    assertNull(cache.relationship(target, first))
    assertEquals(MetroUsageRelationship.INJECTED_AT, cache.relationship(target, second))
  }

  fun testOrdinaryKotlinUsagesDoNotBuildAColdIndexInManualMode() {
    val resolution = useManualRefresh()
    val file = configureInjectedService()
    val target = file.declarationsIncludingNested().klass("Service")
    assertColdSearchDoesNotBuildIndex(resolution, target)
  }

  fun testOrdinaryKotlinUsagesDoNotBuildAColdIndexInAutomaticMode() {
    val resolution = useManualRefresh()
    val window = AutomaticRefreshWindow(nowMillis = { 0L })
    window.changed()
    resolution.setAutomaticRefreshWindowForTest(window)
    MetroSettings.getInstance(project).state.automaticallyRefreshGraphData = true
    resolution.settingsChanged()
    val file =
      myFixture.addFileToProject(
        "test/AutomaticUsages.kt",
        """
        package test

        import dev.zacsweers.metro.Inject

        @Inject class Service
        @Inject class Consumer(val service: Service)
        """
          .trimIndent(),
      ) as KtFile
    val target = file.declarationsIncludingNested().klass("Service")
    assertColdSearchDoesNotBuildIndex(resolution, target)
  }

  fun testOrdinaryKotlinUsagesDoNotRebuildAStaleIndexInManualMode() {
    val resolution = useManualRefresh()
    val file = configureInjectedService()
    val target = file.declarationsIncludingNested().klass("Service")
    resolution.awaitIndex(file)
    val initialTree = myFixture.getUsageViewTreeTextRepresentation(target)
    assertTrue(initialTree, "Injected at" in initialTree)
    val builds = AtomicInteger()
    resolution.setResolutionCandidatePreparedObserver { builds.incrementAndGet() }
    try {
      val document = checkNotNull(PsiDocumentManager.getInstance(project).getDocument(file))
      WriteCommandAction.runWriteCommandAction(project) {
        document.insertString(document.textLength, "\n\n@Inject class Added")
      }
      PsiDocumentManager.getInstance(project).commitAllDocuments()
      awaitCoordinator(resolution)
      assertTrue(resolution.cachedUsageIndexes(target).isEmpty())

      assertOrdinaryUsageTree(target)

      awaitCoordinator(resolution)
      assertEquals(0, builds.get())
      assertTrue(resolution.cachedUsageIndexes(target).isEmpty())
      assertNull(resolution.indexBuildProgress.value)
    } finally {
      resolution.setResolutionCandidatePreparedObserver(null)
    }
  }

  fun testOrdinaryKotlinUsagesFinishWhileAManualRefreshIsPaused() {
    val resolution = useManualRefresh()
    val file = configureInjectedService()
    val target = file.declarationsIncludingNested().klass("Service")
    val handler =
      checkNotNull(MetroFindUsagesHandlerFactory().createFindUsagesHandler(target, false))
    val options =
      handler.findUsagesOptions.apply { searchScope = GlobalSearchScope.projectScope(project) }
    val prepared = CompletableFuture<Unit>()
    val release = CountDownLatch(1)
    val indicator = EmptyProgressIndicator()
    var search: CompletableFuture<List<UsageInfo>>? = null
    resolution.setResolutionCandidatePreparedObserver {
      prepared.complete(Unit)
      check(release.await(60, TimeUnit.SECONDS))
    }
    try {
      checkNotNull(resolution.refreshGraphData())
      PlatformTestUtil.waitForFuture(prepared, 30_000)
      assertTrue(resolution.isExplicitGraphRefreshPending)
      search = CompletableFuture.supplyAsync {
        val usages = mutableListOf<UsageInfo>()
        ProgressManager.getInstance()
          .runProcess(
            {
              handler.processElementUsages(
                target,
                Processor { usage ->
                  usages += usage
                  true
                },
                options,
              )
            },
            indicator,
          )
        usages.toList()
      }

      PlatformTestUtil.waitForFuture(search, 30_000)
      val usages = search.join()
      assertEquals(1, usages.size)
      assertEquals("Service", usages.single().element?.text)
      assertEquals(1L, release.count)
      assertTrue(resolution.isExplicitGraphRefreshPending)
    } finally {
      release.countDown()
      resolution.setResolutionCandidatePreparedObserver(null)
      indicator.cancel()
      search?.let { PlatformTestUtil.waitForFuture(it.handle { _, _ -> Unit }, 30_000) }
      awaitCoordinator(resolution)
    }
  }

  fun testCustomSearcherReusesThePreparedCollection() {
    val file = configureSharedService()
    val target = file.declarationsIncludingNested().klass("Service")
    val options = searchOptions()
    val prepared = runBlocking { collectMetroUsages(target, options) }
    val collected = mutableListOf<Usage>()

    val search = CompletableFuture.runAsync {
      ProgressManager.getInstance()
        .runProcess(
          {
            MetroUsageSearcher()
              .processElementUsages(
                target,
                Processor { usage ->
                  collected += usage
                  true
                },
                options,
              )
          },
          EmptyProgressIndicator(),
        )
    }
    PlatformTestUtil.waitForFuture(search, 30_000)
    search.join()

    assertEquals(2, prepared.size)
    assertEquals(prepared.size, collected.size)
    for (index in prepared.indices) {
      assertSame(prepared[index], collected[index])
    }

    val nextSearch = runBlocking { collectMetroUsages(target, searchOptions()) }
    assertNotSame(prepared, nextSearch)
    assertEquals(foundUsages(prepared), foundUsages(nextSearch))
  }

  fun testSearchCollectionTracksItsTargetAndScope() {
    val file = configureSharedService()
    val declarations = file.declarationsIncludingNested()
    val target = declarations.klass("Service")
    val options = searchOptions()
    val initial = runBlocking { collectMetroUsages(target, options) }
    assertEquals(2, initial.size)

    val accessor = declarations.property("firstService")
    val provider = runBlocking { collectMetroUsages(accessor, options) }
    assertEquals(listOf(FoundUsage("Service", "Provided by")), foundUsages(provider))

    options.searchScope = LocalSearchScope(declarations.klass("FirstGraph"))
    val scoped = runBlocking { collectMetroUsages(target, options) }
    assertEquals(listOf(FoundUsage("FirstGraph.firstService", "Injected at")), foundUsages(scoped))
  }

  fun testSearchCollectionTracksThePinnedGraph() {
    val file = configureSharedService()
    val target = file.declarationsIncludingNested().klass("Service")
    val options = searchOptions()
    assertEquals(2, runBlocking { collectMetroUsages(target, options) }.size)

    val index = project.service<MetroResolutionService>().awaitIndex(file)
    val graph = index.graphs.single { it.name == "FirstGraph" }
    project.service<GraphContextPinService>().pin(index.contextsFor(graph).single().path)

    val pinned = runBlocking { collectMetroUsages(target, options) }
    assertEquals(listOf(FoundUsage("FirstGraph.firstService", "Injected at")), foundUsages(pinned))

    project.service<GraphContextPinService>().clear()
    assertEquals(2, runBlocking { collectMetroUsages(target, options) }.size)
  }

  fun testSearchCollectionTracksIndexRefreshes() {
    val file = configureSharedService()
    val target = file.declarationsIncludingNested().klass("Service")
    val options = searchOptions()
    val service = project.service<MetroResolutionService>()
    val initialIndex = service.awaitIndex(file)
    val initial = runBlocking { collectMetroUsages(target, options) }

    service.refreshGraphData()
    val updatedIndex = service.awaitIndex(file)
    assertNotSame(initialIndex.generationToken, updatedIndex.generationToken)

    val updated = runBlocking { collectMetroUsages(target, options) }
    assertNotSame(initial, updated)
    assertEquals(foundUsages(initial), foundUsages(updated))
  }

  fun testUnrelatedDeclarationsAndExcludedScopesProduceNoMetroUsages() {
    val file =
      myFixture.configureMetroFile(
        """
        interface Service
        @Inject class Consumer(val service: Service)

        @DependencyGraph
        interface AppGraph {
          val consumer: Consumer
          @Provides fun provideService(): Service = object : Service {}
        }

        fun unrelated() = Unit
        """,
      )
    project.service<MetroResolutionService>().awaitIndex(file)
    val declarations = file.declarationsIncludingNested()
    val provider = declarations.function("provideService")

    assertTrue(metroUsages(declarations.function("unrelated")).isEmpty())
    assertTrue(metroUsages(provider, LocalSearchScope(provider)).isEmpty())
  }

  fun testDisabledMetroModuleProducesNoMetroUsages() {
    val file =
      myFixture.configureMetroFile(
        """
        @Inject class Service
        @DependencyGraph interface AppGraph {
          val service: Service
        }
        """,
      )
    val service = file.declarationsIncludingNested().klass("Service")
    project.clearMetroOptions()

    assertTrue(metroUsages(service).isEmpty())
  }

  fun testDumbModeProducesNoMetroUsages() {
    val file =
      myFixture.configureMetroFile(
        """
        @Inject class Service
        @DependencyGraph interface AppGraph {
          val service: Service
        }
        """,
      )
    val service = file.declarationsIncludingNested().klass("Service")

    DumbModeTestUtils.runInDumbModeSynchronously(project) {
      assertTrue(metroUsages(service).isEmpty())
    }
  }

  fun testInvalidTargetProducesNoMetroUsages() {
    val file =
      myFixture.configureMetroFile(
        """
        interface Service
        @DependencyGraph interface AppGraph {
          val service: Service
          @Provides fun provideService(): Service = object : Service {}
        }
        """,
      )
    val provider = file.declarationsIncludingNested().function("provideService")
    WriteCommandAction.runWriteCommandAction(project) { provider.delete() }

    assertFalse(provider.isValid)
    assertTrue(metroUsages(provider).isEmpty())
  }

  private fun metroUsages(
    target: PsiElement,
    scope: SearchScope = GlobalSearchScope.projectScope(project),
  ): List<FoundUsage> {
    val usages = mutableListOf<Usage>()
    val options = FindUsagesOptions(project).apply { searchScope = scope }
    usages += runBlocking { collectMetroUsages(target, options) }
    return foundUsages(usages)
  }

  private fun useManualRefresh(): MetroResolutionService {
    MetroSettings.getInstance(project).state.automaticallyRefreshGraphData = false
    val resolution = project.service<MetroResolutionService>()
    resolution.settingsChanged()
    awaitCoordinator(resolution)
    return resolution
  }

  private fun configureInjectedService(): KtFile {
    return myFixture.configureMetroFile(
      """
      @Inject class <caret>Service
      @Inject class Consumer(val service: Service)
      """,
    )
  }

  private fun assertOrdinaryUsageTree(target: PsiElement) {
    val usageTree = myFixture.getUsageViewTreeTextRepresentation(target)
    assertEquals(usageTree, 1, Regex("service: Service").findAll(usageTree).count())
    assertFalse(usageTree, "Injected at" in usageTree)
  }

  private fun assertColdSearchDoesNotBuildIndex(
    resolution: MetroResolutionService,
    target: PsiElement,
  ) {
    awaitCoordinator(resolution)
    val builds = AtomicInteger()
    resolution.setResolutionCandidatePreparedObserver { builds.incrementAndGet() }
    try {
      assertTrue(resolution.cachedUsageIndexes(target).isEmpty())

      assertOrdinaryUsageTree(target)

      awaitCoordinator(resolution)
      assertEquals(0, builds.get())
      assertTrue(resolution.cachedUsageIndexes(target).isEmpty())
      assertNull(resolution.indexBuildProgress.value)
    } finally {
      resolution.setResolutionCandidatePreparedObserver(null)
    }
  }

  private fun awaitCoordinator(resolution: MetroResolutionService) {
    val completion = CompletableFuture.runAsync {
      runBlocking { withTimeout(30_000) { resolution.awaitCoordinatorBarrier() } }
    }
    PlatformTestUtil.waitForFuture(completion, 30_000)
  }

  private fun foundUsages(usages: List<Usage>): List<FoundUsage> {
    return usages.map { usage ->
      val element = (usage as PsiElementUsage).element
      val declaration =
        when (element) {
          is KtDeclaration -> element
          else -> PsiTreeUtil.getParentOfType(element, KtDeclaration::class.java, false)
        }
      checkNotNull(declaration)
      FoundUsage(declaration.testName(), (usage as UsageWithType).usageType.toString())
    }
  }

  private fun configureSharedService(): KtFile {
    val file =
      myFixture.configureMetroFile(
        """
        @Inject class Service

        @DependencyGraph interface FirstGraph {
          val firstService: Service
        }

        @DependencyGraph interface SecondGraph {
          val secondService: Service
        }
        """,
      )
    project.service<MetroResolutionService>().awaitIndex(file)
    return file
  }

  private fun searchOptions(): FindUsagesOptions {
    return FindUsagesOptions(project).apply {
      searchScope = GlobalSearchScope.projectScope(project)
      fastTrack = SearchRequestCollector(SearchSession())
    }
  }
}

private data class FoundUsage(val declaration: String, val relationship: String)

private fun KtDeclaration.testName(): String {
  val name = (this as? KtNamedDeclaration)?.name ?: text
  val owner = ownerName()
  return if (owner == null) name else "$owner.$name"
}

private fun KtDeclaration.ownerName(): String? {
  return PsiTreeUtil.getParentOfType(parent, KtNamedDeclaration::class.java, false)?.name
}
