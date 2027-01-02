// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.idea

import androidx.tracing.wire.TraceDriver
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.command.WriteCommandAction
import com.intellij.openapi.components.service
import com.intellij.openapi.progress.ProcessCanceledException
import com.intellij.openapi.util.Disposer
import com.intellij.psi.PsiDocumentManager
import com.intellij.testFramework.PlatformTestUtil
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import com.intellij.util.ui.UIUtil
import dev.zacsweers.metro.compiler.MetroClassIds
import dev.zacsweers.metro.compiler.MetroOptions.DiagnosticSeverity
import dev.zacsweers.metro.compiler.diagnostics.DiagnosticSection
import dev.zacsweers.metro.compiler.diagnostics.MetroDiagnosticId
import dev.zacsweers.metro.compiler.diagnostics.MetroSeverity
import dev.zacsweers.metro.compiler.graph.toTraceEntry
import dev.zacsweers.metro.idea.graph.GraphValidationProgress
import dev.zacsweers.metro.idea.graph.IncompleteGraphAnalysis
import dev.zacsweers.metro.idea.graph.KaBindingGraph
import dev.zacsweers.metro.idea.graph.KaGraphValidationResult
import dev.zacsweers.metro.idea.graph.MetroGraphValidationService
import dev.zacsweers.metro.idea.graph.ValidationInput
import dev.zacsweers.metro.idea.graph.ValidationInputCapture
import dev.zacsweers.metro.idea.graph.ValidationSourceSnapshot
import dev.zacsweers.metro.idea.graph.runGraphValidation
import dev.zacsweers.metro.idea.index.MetroResolutionService
import dev.zacsweers.metro.idea.index.retryCancelledIndexBuild
import dev.zacsweers.metro.idea.model.BindingIndex
import dev.zacsweers.metro.idea.model.DeclarationResolutionScope
import dev.zacsweers.metro.idea.model.GraphQueryContext
import dev.zacsweers.metro.idea.model.KaAnnotationValueSnapshot
import dev.zacsweers.metro.idea.model.KaBinding
import dev.zacsweers.metro.idea.tracing.IdeTraceOutput
import dev.zacsweers.metro.idea.tracing.IdeTraceRecorder
import dev.zacsweers.metro.idea.tracing.IdeTraceState
import dev.zacsweers.metro.idea.tracing.MetroIdeTracingService
import dev.zacsweers.metro.idea.tracing.RecordingIdeTraceSink
import java.util.concurrent.CompletableFuture
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.jetbrains.kotlin.psi.KtDeclaration
import org.jetbrains.kotlin.psi.KtFile
import org.jetbrains.kotlin.psi.KtNamedFunction
import org.jetbrains.kotlin.psi.KtParameter
import org.jetbrains.kotlin.psi.KtProperty

/** Seals graphs through [MetroGraphValidationService] and asserts the reported diagnostics. */
class MetroGraphValidationTest : BasePlatformTestCase() {

  override fun setUp() {
    super.setUp()
    project.setMetroOptions()
    module.addMetroRuntimeLibrary()
    // Results are retained across index invalidation by design, so they survive across tests
    // sharing this project. Start each test clean.
    project.service<MetroGraphValidationService>().clearResults()
  }

  /**
   * Refreshes graph data and waits for the new index. Use it before asserting that a cached result
   * is fresh. Freshness is checked against the presentation generation. Manual refresh mode only
   * publishes that generation on a refresh.
   */
  private fun refreshedIndex(file: KtFile): BindingIndex {
    val service = project.service<MetroResolutionService>()
    service.refreshGraphData()
    return service.awaitIndex(file)
  }

  private fun validate(
    source: String,
    graphName: String = "AppGraph",
  ): KaGraphValidationResult.Completed {
    return validateResult(source, graphName).requireCompleted()
  }

  private fun validateResult(
    source: String,
    graphName: String = "AppGraph",
  ): KaGraphValidationResult {
    return validateResult(myFixture.configureMetroFile(source), graphName)
  }

  private fun validateResult(file: KtFile, graphName: String): KaGraphValidationResult {
    val index = project.service<MetroResolutionService>().awaitIndex(file)
    val graph = index.graphs.single { it.name == graphName }
    return project
      .service<MetroGraphValidationService>()
      .validate(file, index.contextsFor(graph).single())
  }

  /** Validates [graphName] under one `parentBindingOverrideSeverity` value. */
  private fun validateOverrides(
    source: String,
    graphName: String = "ChildGraph",
    severity: DiagnosticSeverity = DiagnosticSeverity.ERROR,
  ): KaGraphValidationResult.Completed {
    project.setMetroOptions("parent-binding-override-severity" to severity.name)
    return validate(source, graphName)
  }

  private fun validateWithoutLibraryResolution(
    source: String,
    graphName: String = "AppGraph",
  ): KaGraphValidationResult.Completed {
    val settings = MetroSettings.getInstance(project).state
    val previous = settings.resolveFromLibraries
    settings.resolveFromLibraries = false
    return try {
      validate(source, graphName)
    } finally {
      settings.resolveFromLibraries = previous
    }
  }

  /** Uses the real service entrypoints with an isolated in-memory capture for this assertion. */
  private fun recordValidationTrace(block: () -> Unit): RecordingIdeTraceSink {
    val captureScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val sink = RecordingIdeTraceSink()
    val recorder = IdeTraceRecorder(captureScope, { IdeTraceOutput(TraceDriver(sink)) })
    val tracing = project.service<MetroIdeTracingService>()
    val previous = tracing.setRecorderForTest(recorder)
    try {
      recorder.start()
      runBlocking {
        withTimeout(30_000) { recorder.state.first { it == IdeTraceState.RECORDING } }
      }
      block()
    } finally {
      try {
        recorder.stop()
        runBlocking {
          withTimeout(30_000) { recorder.state.first { it == IdeTraceState.IDLE } }
        }
      } finally {
        tracing.setRecorderForTest(previous)
        captureScope.cancel()
      }
    }
    return sink
  }

  fun testTracingReportsCacheReuseWithoutRepeatingTheGraphSeal() {
    val file = myFixture.configureMetroFile("@DependencyGraph interface AppGraph")
    val index = refreshedIndex(file)
    val context = index.contextsFor(index.graphs.single()).single()
    val validation = project.service<MetroGraphValidationService>()

    val sink = recordValidationTrace {
      val first = validation.validate(file, context)
      assertSame(first, validation.validate(file, context))
    }

    val operations = sink.results("validation")
    assertEquals(2, operations.size)
    assertEquals(listOf("miss", "hit"), operations.map { it.metadata["cache"] })
    assertEquals(listOf("1", "0"), operations.map { it.metadata["sealed_graphs"] })
    assertEquals(1, sink.results("validation.seal").size)
    val captures = sink.results("validation.capture")
    assertEquals(2, captures.size)
    assertTrue(captures.all { it.metadata["read_attempts"] == "1" })
    assertEquals(
      listOf("published", "no_changes"),
      sink.results("validation.publish").map { it.metadata["outcome"] },
    )
    assertEquals(1, sink.closeCount)
  }

  fun testUnexpectedFailureReturnsInternalError() {
    val file = myFixture.configureMetroFile("@DependencyGraph interface AppGraph")
    val index = project.service<MetroResolutionService>().awaitIndex(file)
    val context = index.contextsFor(index.graphs.single()).single()
    val failure = IllegalStateException("broken model")
    var reported: Throwable? = null

    val result =
      runGraphValidation(
        context = context,
        graphName = "test.AppGraph",
        onInternalError = { reported = it },
      ) {
        throw failure
      }

    assertTrue(result is KaGraphValidationResult.InternalError)
    result as KaGraphValidationResult.InternalError
    assertSame(context, result.context)
    assertSame(failure, result.cause)
    assertSame(failure, reported)
  }

  fun testExpectedAnalysisLimitReturnsIncompleteWithoutLoggingAnInternalError() {
    val file = myFixture.configureMetroFile("@DependencyGraph interface AppGraph")
    val index = project.service<MetroResolutionService>().awaitIndex(file)
    val context = index.contextsFor(index.graphs.single()).single()
    val reason = "source assisted-factory analysis reached its type-depth limit"
    var reported: Throwable? = null

    val result =
      runGraphValidation(
        context = context,
        graphName = "test.AppGraph",
        onInternalError = { reported = it },
      ) {
        throw IncompleteGraphAnalysis(reason)
      }

    assertTrue(result is KaGraphValidationResult.Incomplete)
    result as KaGraphValidationResult.Incomplete
    assertSame(context, result.context)
    assertEquals(reason, result.reason)
    assertNull(reported)
  }

  fun testCancellationEscapesInternalErrorBoundary() {
    val file = myFixture.configureMetroFile("@DependencyGraph interface AppGraph")
    val index = project.service<MetroResolutionService>().awaitIndex(file)
    val context = index.contextsFor(index.graphs.single()).single()
    val cancellation = CancellationException("cancelled")
    var reported: Throwable? = null

    try {
      runGraphValidation(
        context = context,
        graphName = "test.AppGraph",
        onInternalError = { reported = it },
      ) {
        throw cancellation
      }
      fail("Expected cancellation")
    } catch (e: CancellationException) {
      assertSame(cancellation, e)
    }
    assertNull(reported)
  }

  fun testPlatformCancellationEscapesInternalErrorBoundary() {
    val file = myFixture.configureMetroFile("@DependencyGraph interface AppGraph")
    val index = project.service<MetroResolutionService>().awaitIndex(file)
    val context = index.contextsFor(index.graphs.single()).single()
    val cancellation = ProcessCanceledException()
    var reported: Throwable? = null

    try {
      runGraphValidation(
        context = context,
        graphName = "test.AppGraph",
        onInternalError = { reported = it },
      ) {
        throw cancellation
      }
      fail("Expected platform cancellation")
    } catch (e: ProcessCanceledException) {
      assertSame(cancellation, e)
    }
    assertNull(reported)
  }

  fun testPlatformCancellationRetriesGraphValidation() {
    val file = myFixture.configureMetroFile("@DependencyGraph interface AppGraph")
    val index = project.service<MetroResolutionService>().awaitIndex(file)
    val context = index.contextsFor(index.graphs.single()).single()
    val expected = project.service<MetroGraphValidationService>().validate(file, context)
    var attempts = 0
    var reported: Throwable? = null

    val result = runBlocking {
      retryCancelledIndexBuild {
        runGraphValidation(
          context = context,
          graphName = "test.AppGraph",
          onInternalError = { reported = it },
        ) {
          attempts++
          if (attempts == 1) throw ProcessCanceledException()
          expected.requireCompleted()
        }
      }
    }

    assertSame(expected, result)
    assertEquals(2, attempts)
    assertNull(reported)
  }

  fun testCleanGraphHasNoDiagnostics() {
    val result =
      validate(
        """

        interface Service
        interface Analytics

        @Inject class ServiceImpl : Service

        interface ServiceBindings {
          @Binds fun bindService(impl: ServiceImpl): Service
        }

        @Inject @ContributesIntoSet(AppScope::class) class DebugAnalytics : Analytics

        @Inject class Consumer(val service: Service, val analytics: Set<Analytics>)

        @DependencyGraph(AppScope::class, bindingContainers = [ServiceBindings::class])
        interface AppGraph {
          val consumer: Consumer
        }
        """,
      )
    assertTrue(result.diagnostics.joinToString { it.render() }, result.diagnostics.isEmpty())
    val topology = result.topology!!
    assertTrue(topology.sortedKeys.any { it.renderedType == "test.Consumer" })
    assertTrue(topology.deferredTypes.isEmpty())
    // The multibinding node participates in the sealed bindings
    assertTrue(
      result.bindings.any { key, _ -> key.renderedType.startsWith("kotlin.collections.Set") },
    )
  }

  fun testIncludedDependencyInstanceCanSatisfyContainerProvider() {
    val result =
      validate(
        """
        interface Bar {
          val a: Int
        }

        @BindingContainer
        object Foo {
          @Provides fun value(bar: Bar): String = bar.a.toString()
        }

        @DependencyGraph(bindingContainers = [Foo::class])
        interface AppGraph {
          val value: String

          @DependencyGraph.Factory
          interface Factory {
            fun create(@Includes bar: Bar): AppGraph
          }
        }
        """,
      )

    assertTrue(result.diagnostics.joinToString { it.render() }, result.diagnostics.isEmpty())
    assertTrue(
      result.bindings.any { key, binding ->
        key.renderedType == "test.Bar" && binding is KaBinding.BoundInstance && binding.isGraphInput
      },
    )
  }

  fun testChildFactoryInputSupersedesTheSameParentInput() {
    val file =
      myFixture.configureMetroFile(
        """
        interface ExternalDependency

        @GraphExtension
        interface ChildGraph {
          val dependency: ExternalDependency

          @GraphExtension.Factory
          interface Factory {
            fun create(@Includes childDependency: ExternalDependency): ChildGraph
          }
        }

        @DependencyGraph
        interface AppGraph {
          val childFactory: ChildGraph.Factory

          @DependencyGraph.Factory
          interface Factory {
            fun create(@Includes parentDependency: ExternalDependency): AppGraph
          }
        }
        """,
      )
    val index = project.service<MetroResolutionService>().awaitIndex(file)
    val parent = index.graphs.single { it.name == "AppGraph" }
    val results =
      project.service<MetroGraphValidationService>().validateWithExtensions(file, parent)
    val childResult = results.first().requireCompleted()

    assertTrue(
      childResult.diagnostics.joinToString { it.render() },
      childResult.diagnostics.isEmpty(),
    )
    assertTrue(
      childResult.bindings.any { key, binding ->
        key.renderedType == "test.ExternalDependency" &&
          binding is KaBinding.BoundInstance &&
          (binding.pointer.element as? KtParameter)?.name == "childDependency"
      },
    )
  }

  fun testMissingBindingIsReportedWithRequestTrace() {
    val result =
      validate(
        """

        interface MissingThing

        @DependencyGraph
        interface AppGraph {
          val missing: MissingThing
        }
        """,
      )
    val diagnostic = result.diagnostics.single()
    assertEquals(MetroDiagnosticId.MISSING_BINDING, diagnostic.id)
    val rendered = diagnostic.render()
    assertTrue(rendered, "No binding found for MissingThing" in rendered)
    assertTrue(rendered, "MissingThing is requested at test.AppGraph.missing" in rendered)
  }

  fun testTransitiveMissingBindingTraceReachesGraphAccessor() {
    val result =
      validate(
        """
        interface Missing
        @Inject class Target(val missing: Missing)
        @Inject class Outer(val target: Target)

        @DependencyGraph interface AppGraph {
          val entryPoint: Outer
        }
        """,
      )

    val diagnostic = result.diagnostics.single()
    assertEquals(MetroDiagnosticId.MISSING_BINDING, diagnostic.id)
    val rendered = diagnostic.render()
    assertTrue(rendered, "Missing is injected at" in rendered)
    assertTrue(rendered, "Target is injected at" in rendered)
    assertTrue(rendered, "Outer is requested at test.AppGraph.entryPoint" in rendered)
  }

  fun testOptionalAbsenceIsNotAnError() {
    val result =
      validate(
        """

        interface HttpClient

        @DependencyGraph
        interface AppGraph {
          @OptionalBinding val httpClient: HttpClient? get() = null
        }
        """,
      )
    assertTrue(result.diagnostics.joinToString { it.render() }, result.diagnostics.isEmpty())
  }

  fun testRequiredAccessorWinsWhenOptionalAccessorForSameKeyComesFirst() {
    val result =
      validate(
        """

        interface HttpClient

        @DependencyGraph
        interface AppGraph {
          @OptionalBinding fun optionalHttpClient(): HttpClient = error("unused")
          val requiredHttpClient: HttpClient
        }
        """,
      )

    val diagnostic = result.diagnostics.single()
    assertEquals(MetroDiagnosticId.MISSING_BINDING, diagnostic.id)
    assertTrue(diagnostic.render(), "requiredHttpClient" in diagnostic.render())
  }

  fun testHardCycleAbortsWithDependencyCycle() {
    val result =
      validate(
        """

        @Inject class A(val b: B)
        @Inject class B(val a: A)

        @DependencyGraph
        interface AppGraph {
          val a: A
        }
        """,
      )
    assertEquals(
      listOf(MetroDiagnosticId.DEPENDENCY_CYCLE),
      result.diagnostics.map { it.id },
    )
    assertNull(result.topology)
  }

  fun testCycleNavigatesToEachProviderInTheDependencyTrace() {
    val result =
      validate(
        """
        class A(val b: B)
        class B(val c: C)
        class C(val a: A)

        @DependencyGraph
        interface AppGraph {
          val a: A

          @Provides fun provideA(b: B): A = A(b)
          @Provides fun provideB(c: C): B = B(c)
          @Provides fun provideC(a: A): C = C(a)
        }
        """,
      )

    val cycle = result.diagnostics.single()
    assertEquals(MetroDiagnosticId.DEPENDENCY_CYCLE, cycle.id)
    val trace =
      cycle.diagnostic.sections.filterIsInstance<DiagnosticSection.BindingTrace>().single()
    assertEquals(trace.entries.dropLast(1), cycle.stack.map { it.toTraceEntry() })

    // The trace can start at any edge. Each entry navigates to the provider requesting its key.
    val providers = cycle.stack.map { (it.pointer?.element as? KtDeclaration)?.name }
    assertEquals(setOf("provideA", "provideB", "provideC"), providers.toSet())
    assertEquals(providers.first(), providers.last())
    assertEquals(
      providers.drop(1),
      cycle.related.map { (it.pointer.element as? KtDeclaration)?.name },
    )
  }

  fun testProviderBreaksCycle() {
    val result =
      validate(
        """

        @Inject class A(val b: Provider<B>)
        @Inject class B(val a: A)

        @DependencyGraph
        interface AppGraph {
          val a: A
        }
        """,
      )
    assertTrue(result.diagnostics.joinToString { it.render() }, result.diagnostics.isEmpty())
    assertTrue(result.topology!!.deferredTypes.isNotEmpty())
  }

  fun testRepeatedOptionalBindingDeclarationsAreNotDuplicates() {
    project.setMetroOptions("enable-dagger-runtime-interop" to "true")
    myFixture.addFileToProject(
      "dagger/BindsOptionalOf.kt",
      "package dagger\n\nannotation class BindsOptionalOf",
    )
    myFixture.addFileToProject("java/util/Optional.kt", "package java.util\n\nclass Optional<T>")
    val result =
      validate(
        """
        import dagger.BindsOptionalOf
        import java.util.Optional

        interface Service

        @BindingContainer
        interface FirstBindings {
          @BindsOptionalOf fun optionalService(): Service
        }

        @BindingContainer
        interface SecondBindings {
          @BindsOptionalOf fun optionalService(): Service
        }

        @DependencyGraph(bindingContainers = [FirstBindings::class, SecondBindings::class])
        interface AppGraph {
          val service: Optional<Service>
        }
        """,
      )
    assertTrue(result.diagnostics.toString(), result.diagnostics.isEmpty())
  }

  fun testGetterScopedProviderInUnscopedGraph() {
    val result =
      validate(
        """
        @DependencyGraph
        interface AppGraph {
          val text: String

          @Provides @get:SingleIn(AppScope::class)
          val greeting: String get() = "hello"
        }
        """,
      )

    assertEquals(
      listOf(MetroDiagnosticId.INCOMPATIBLY_SCOPED_BINDINGS),
      result.diagnostics.map { it.id },
    )
  }

  fun testPropertyScopedProviderInUnscopedGraph() {
    val result =
      validate(
        """
        @DependencyGraph
        interface AppGraph {
          val text: String

          @Provides @SingleIn(AppScope::class)
          val greeting: String get() = "hello"
        }
        """,
      )

    assertEquals(
      listOf(MetroDiagnosticId.INCOMPATIBLY_SCOPED_BINDINGS),
      result.diagnostics.map { it.id },
    )
  }

  fun testChildDeclaredParentScopedProvidesReportsIncompatibleScope() {
    // The scope names an ancestor but the declaration is the child's own, so it stays local and
    // must fail scope validation like the compiler's node scopes, which exclude parent scopes.
    val result =
      validate(
        """
        class Value

        @GraphExtension
        interface ChildGraph {
          val value: Value

          @Provides @SingleIn(AppScope::class) fun provideValue(): Value = Value()
        }

        @SingleIn(AppScope::class)
        @DependencyGraph(AppScope::class)
        interface AppGraph {
          val childGraph: ChildGraph
        }
        """,
        graphName = "ChildGraph",
      )
    val diagnostic = result.diagnostics.single()
    assertEquals(MetroDiagnosticId.INCOMPATIBLY_SCOPED_BINDINGS, diagnostic.id)
    assertTrue(diagnostic.render(), "ChildGraph (unscoped)" in diagnostic.render())
  }

  fun testChildIncludedContainerParentScopedProvidesStaysLocal() {
    val result =
      validate(
        """
        class Value

        @BindingContainer
        interface ChildBindings {
          companion object {
            @Provides @SingleIn(AppScope::class) fun provideValue(): Value = Value()
          }
        }

        @GraphExtension(bindingContainers = [ChildBindings::class])
        interface ChildGraph {
          val value: Value
        }

        @SingleIn(AppScope::class)
        @DependencyGraph(AppScope::class)
        interface AppGraph {
          val childGraph: ChildGraph
        }
        """,
        graphName = "ChildGraph",
      )
    val diagnostic = result.diagnostics.single()
    assertEquals(MetroDiagnosticId.INCOMPATIBLY_SCOPED_BINDINGS, diagnostic.id)
  }

  fun testDuplicateBindingsAreReported() {
    val result =
      validate(
        """

        interface UrlProviders {
          @Provides fun provideUrl(): String = "a"
          @Provides fun provideOtherUrl(): String = "b"
        }

        @DependencyGraph(bindingContainers = [UrlProviders::class])
        interface AppGraph {
          val url: String
        }
        """,
      )
    assertEquals(listOf(MetroDiagnosticId.DUPLICATE_BINDING), result.diagnostics.map { it.id })
    val diagnostic = result.diagnostics.single()
    assertTrue(diagnostic.render(), "Multiple bindings found for" in diagnostic.render())
    // The duplicate sources ride along for navigation
    assertEquals(2, diagnostic.related.size)
  }

  fun testChildInheritedGenericProviderSupersedesTheSameParentDeclaration() {
    val result =
      validate(
        """
        interface GenericProviders<T> {
          @Provides fun provideText(value: T): String = value.toString()
        }

        @GraphExtension
        interface ChildGraph : GenericProviders<Int> {
          val text: String
        }

        @DependencyGraph
        interface AppGraph : GenericProviders<Int> {
          val child: ChildGraph

          @Provides fun provideInt(): Int = 1
        }
        """,
        graphName = "ChildGraph",
      )

    assertTrue(result.diagnostics.joinToString { it.render() }, result.diagnostics.isEmpty())
    val childBinding =
      result.bindings.asMap().values.single {
        it is KaBinding.Provided && it.typeKey.renderedType == "kotlin.String"
      }
    assertEquals(result.graph.declarationId, childBinding.ownerGraphId)
  }

  fun testChildInheritedGenericAliasSupersedesTheSameParentDeclaration() {
    val result =
      validate(
        """
        interface Service
        @Inject class RealService : Service

        interface GenericBindings<T : Service> {
          @Binds fun bindService(value: T): Service
        }

        @GraphExtension
        interface ChildGraph : GenericBindings<RealService> {
          val service: Service
        }

        @DependencyGraph
        interface AppGraph : GenericBindings<RealService> {
          val child: ChildGraph
        }
        """,
        graphName = "ChildGraph",
      )

    assertTrue(result.diagnostics.joinToString { it.render() }, result.diagnostics.isEmpty())
    val childBinding =
      result.bindings.asMap().values.single {
        it is KaBinding.Alias && it.typeKey.renderedType == "test.Service"
      }
    assertEquals(result.graph.declarationId, childBinding.ownerGraphId)
  }

  /** The account graph owns the loader requested through its descendant's ViewModel map. */
  fun testGrandchildUsesNearestAncestorContributedProvides() {
    module.addKotlinStdlibLibrary()
    val file =
      myFixture.configureMetroFile(
        """
        import kotlin.reflect.KClass

        abstract class AccountScope
        abstract class ViewModelScope
        interface ImageLoader
        class RealImageLoader : ImageLoader
        interface ViewModel

        @ContributesTo(AppScope::class)
        interface AppImageLoaderModule {
          @Provides @SingleIn(AppScope::class)
          fun appImageLoader(): ImageLoader = RealImageLoader()
        }

        @ContributesTo(AccountScope::class)
        interface AccountImageLoaderModule {
          @Provides @SingleIn(AccountScope::class)
          fun accountImageLoader(): ImageLoader = RealImageLoader()
        }

        @ContributesIntoMap(ViewModelScope::class)
        @ClassKey
        @Inject class AvatarCropperViewModel(val imageLoader: ImageLoader) : ViewModel

        @GraphExtension(ViewModelScope::class)
        interface ViewModelGraph {
          val viewModels: Map<KClass<*>, ViewModel>
        }

        @GraphExtension(AccountScope::class)
        interface AccountGraph {
          val viewModels: ViewModelGraph
        }

        @DependencyGraph(AppScope::class)
        interface AppGraph {
          val account: AccountGraph
        }
        """,
      )

    val binding =
      assertNearestAncestorSelection(
        file,
        "imageLoader",
        file.declarationsIncludingNested().function("accountImageLoader"),
      )
    assertTrue(binding is KaBinding.Provided)
  }

  /** A contributed alias keeps its account scope when a descendant requests the shared API. */
  fun testGrandchildUsesNearestAncestorContributedBinding() {
    val file =
      myFixture.configureMetroFile(
        """
        abstract class AccountScope
        abstract class ViewModelScope
        interface FileServiceApi

        @ContributesBinding(AppScope::class)
        @SingleIn(AppScope::class)
        @Inject class AppFileServiceApi : FileServiceApi

        @ContributesBinding(AccountScope::class)
        @SingleIn(AccountScope::class)
        @Inject class AccountFileServiceApi : FileServiceApi

        @Inject class FileViewModel(val files: FileServiceApi)

        @GraphExtension(ViewModelScope::class)
        interface ViewModelGraph {
          val viewModel: FileViewModel
        }

        @GraphExtension(AccountScope::class)
        interface AccountGraph {
          val viewModels: ViewModelGraph
        }

        @DependencyGraph(AppScope::class)
        interface AppGraph {
          val account: AccountGraph
        }
        """,
      )

    val binding =
      assertNearestAncestorSelection(
        file,
        "files",
        file.declarationsIncludingNested().klass("AccountFileServiceApi"),
      )
    assertTrue(binding is KaBinding.Alias)
    assertEquals(
      "test.AccountFileServiceApi",
      (binding as KaBinding.Alias).consumedKey?.typeKey?.renderedType,
    )
  }

  /** The closest graph's bindings take precedence even without a scoped lifetime. */
  fun testGrandchildUsesNearestAncestorUnscopedAlias() {
    val file =
      myFixture.configureMetroFile(
        """
        interface ImageLoader
        class AppImageLoader : ImageLoader
        @Inject class AccountImageLoader : ImageLoader
        @Inject class ViewModel(val imageLoader: ImageLoader)

        @GraphExtension
        interface ViewModelGraph {
          val viewModel: ViewModel
        }

        @GraphExtension
        interface AccountGraph {
          val viewModels: ViewModelGraph

          @Binds fun accountImageLoader(loader: AccountImageLoader): ImageLoader
        }

        @DependencyGraph
        interface AppGraph {
          val account: AccountGraph

          @Provides fun appImageLoader(): ImageLoader = AppImageLoader()
        }
        """,
      )

    val binding =
      assertNearestAncestorSelection(
        file,
        "imageLoader",
        file.declarationsIncludingNested().function("accountImageLoader"),
        isScoped = false,
      )
    assertTrue(binding is KaBinding.Alias)
    assertEquals(
      "test.AccountImageLoader",
      (binding as KaBinding.Alias).consumedKey?.typeKey?.renderedType,
    )
  }

  /** Refresh and validation must select the same binding and retain its account graph owner. */
  private fun assertNearestAncestorSelection(
    file: KtFile,
    parameterName: String,
    expectedDeclaration: KtDeclaration,
    isScoped: Boolean = true,
  ): KaBinding {
    val index = refreshedIndex(file)
    val leaf = index.graphs.single { it.name == "ViewModelGraph" }
    val context = index.contextsFor(leaf).single()
    val queryContext = checkNotNull(index.queryContext(context))
    val consumer =
      checkNotNull(
        index.consumerEntryAt(file.declarationsIncludingNested().parameter(parameterName)),
      )
    val selected = index.bindingsFor(consumer, queryContext)
    assertEquals(1, selected.size)
    assertSame(expectedDeclaration, selected.single().pointer.element)

    val app = index.graphs.single { it.name == "AppGraph" }
    val results =
      project.service<MetroGraphValidationService>().validateWithExtensions(file, app).map {
        it.requireCompleted()
      }
    assertEquals(
      listOf("ViewModelGraph", "AccountGraph", "AppGraph"),
      results.map { it.graph.name },
    )
    for (result in results) {
      assertTrue(result.diagnostics.joinToString { it.render() }, result.diagnostics.isEmpty())
    }
    val leafBinding = checkNotNull(results.first().bindings[consumer.key])
    if (isScoped) {
      assertTrue(leafBinding is KaBinding.GraphDependency)
      leafBinding as KaBinding.GraphDependency
      assertTrue(leafBinding.isParentScoped)
      assertEquals("test.AccountGraph", leafBinding.ownerKey.renderedType)
      val accountBinding = checkNotNull(results[1].bindings[consumer.key])
      assertSame(expectedDeclaration, accountBinding.pointer.element)
      return accountBinding
    }
    assertSame(expectedDeclaration, leafBinding.pointer.element)
    assertEquals(results[1].graph.classId, leafBinding.containerId)
    return leafBinding
  }

  /** Ancestor precedence preserves conflicts between providers owned by the same graph. */
  fun testNearestAncestorDuplicateProvidesAreReported() {
    val file =
      myFixture.configureMetroFile(
        """
        abstract class AccountScope
        abstract class ViewModelScope
        class ImageLoader

        @GraphExtension(ViewModelScope::class)
        interface ViewModelGraph {
          val imageLoader: ImageLoader
        }

        @GraphExtension(AccountScope::class)
        interface AccountGraph {
          val viewModels: ViewModelGraph

          @Provides @SingleIn(AccountScope::class)
          fun firstAccountLoader(): ImageLoader = ImageLoader()

          @Provides @SingleIn(AccountScope::class)
          fun secondAccountLoader(): ImageLoader = ImageLoader()
        }

        @DependencyGraph(AppScope::class)
        interface AppGraph {
          val account: AccountGraph

          @Provides @SingleIn(AppScope::class)
          fun appLoader(): ImageLoader = ImageLoader()
        }
        """,
      )
    val index = refreshedIndex(file)
    val declarations = file.declarationsIncludingNested()
    val consumer = checkNotNull(index.consumerEntryAt(declarations.property("imageLoader")))
    val leaf = index.graphs.single { it.name == "ViewModelGraph" }
    val context = index.contextsFor(leaf).single()
    val selected = index.bindingsFor(consumer, checkNotNull(index.queryContext(context)))
    val expectedDeclarations =
      setOf(
        declarations.function("firstAccountLoader"),
        declarations.function("secondAccountLoader"),
      )
    assertEquals(expectedDeclarations, selected.map { it.pointer.element }.toSet())

    val result =
      project.service<MetroGraphValidationService>().validate(file, context).requireCompleted()
    val diagnostic = result.diagnostics.single()
    assertEquals(MetroDiagnosticId.DUPLICATE_BINDING, diagnostic.id)
    assertEquals(expectedDeclarations, diagnostic.related.map { it.pointer.element }.toSet())
  }

  /** Included dependency accessors participate in duplicate checks with ancestor providers. */
  fun testChildIncludedAccessorStillConflictsWithParentProvides() {
    val result =
      validate(
        """
        class ImageLoader

        interface ExternalDependency {
          val imageLoader: ImageLoader
        }

        @GraphExtension
        interface ChildGraph {
          val imageLoader: ImageLoader

          @GraphExtension.Factory
          interface Factory {
            fun create(@Includes dependency: ExternalDependency): ChildGraph
          }
        }

        @DependencyGraph
        interface AppGraph {
          val child: ChildGraph.Factory

          @Provides fun appImageLoader(): ImageLoader = ImageLoader()
        }
        """,
        graphName = "ChildGraph",
      )

    val diagnostic = result.diagnostics.single()
    assertEquals(MetroDiagnosticId.DUPLICATE_BINDING, diagnostic.id)
    assertEquals(2, diagnostic.related.size)
    assertEquals(1, diagnostic.related.filterIsInstance<KaBinding.GraphDependency>().size)
    assertEquals(1, diagnostic.related.filterIsInstance<KaBinding.Provided>().size)
  }

  fun testDifferentInheritedGenericProvidersInOneGraphRemainDuplicates() {
    val result =
      validate(
        """
        interface FirstProviders<T> {
          @Provides fun first(value: T): String = value.toString()
        }

        interface SecondProviders<T> {
          @Provides fun second(value: T): String = value.toString()
        }

        @DependencyGraph
        interface AppGraph : FirstProviders<Int>, SecondProviders<Int> {
          val text: String

          @Provides fun provideInt(): Int = 1
        }
        """,
      )

    assertEquals(listOf(MetroDiagnosticId.DUPLICATE_BINDING), result.diagnostics.map { it.id })
    assertEquals(2, result.diagnostics.single().related.size)
  }

  fun testSetContributionsAreAdditive() {
    val result =
      validate(
        """
        interface Service

        @Inject @ContributesIntoSet(AppScope::class)
        class FirstService : Service

        @Inject @ContributesIntoSet(AppScope::class)
        class SecondService : Service

        @DependencyGraph(AppScope::class)
        interface AppGraph {
          val services: Set<Service>
        }
        """,
      )

    assertTrue(result.diagnostics.joinToString { it.render() }, result.diagnostics.isEmpty())
    assertEquals(
      setOf("FirstService", "SecondService"),
      result.bindings.asMap().values.mapNotNullTo(mutableSetOf()) { binding ->
        binding.implementationName.takeIf { binding.multibindingId != null }
      },
    )
  }

  fun testKeyedCustomSetContributionsRemainMapEntries() {
    project.setMetroOptions("custom-contributes-into-set" to "test/PrioritizedMultibinding")

    val result =
      validate(
        """
        import kotlin.reflect.KClass

        annotation class PrioritizedMultibinding(
          val scope: KClass<*>,
          val priority: Int = Int.MIN_VALUE,
        )

        interface Service

        @Inject @StringKey("first")
        @PrioritizedMultibinding(AppScope::class, priority = 100)
        class FirstMapService : Service

        @Inject @StringKey("second")
        @PrioritizedMultibinding(AppScope::class, priority = 100)
        class SecondMapService : Service

        @Inject @PrioritizedMultibinding(AppScope::class)
        class SetService : Service

        @DependencyGraph(AppScope::class)
        interface AppGraph {
          val mapped: Map<String, Service>
          val collected: Set<Service>
        }
        """,
      )

    assertTrue(result.diagnostics.joinToString { it.render() }, result.diagnostics.isEmpty())
  }

  fun testMixedOrdinaryAndSetAnnotationsStayAdditive() {
    project.setMetroOptions("custom-contributes-binding" to "test/MixedContribution")

    val result =
      validate(
        """
        import kotlin.reflect.KClass

        @Repeatable
        annotation class MixedContribution(
          val scope: KClass<*>,
          val multibinding: Boolean = false,
          val priority: Int = Int.MIN_VALUE,
        )

        interface Service

        @Inject
        @MixedContribution(AppScope::class)
        @MixedContribution(AppScope::class, multibinding = true)
        class SharedService : Service

        @Inject @MixedContribution(AppScope::class, multibinding = true)
        class OtherSetService : Service

        @DependencyGraph(AppScope::class)
        interface AppGraph {
          val service: Service
          val services: Set<Service>
        }
        """,
      )

    assertTrue(result.diagnostics.joinToString { it.render() }, result.diagnostics.isEmpty())
  }

  fun testArrayClassQualifiersKeepComponentTypesAndDimensions() {
    module.addKotlinStdlibLibrary()
    val result =
      validate(
        """
        import kotlin.reflect.KClass

        @Qualifier annotation class ArrayClass(val value: KClass<*> = Array<Array<String>>::class)

        @DependencyGraph interface AppGraph {
          @ArrayClass(Array<String>::class) val strings: String
          @ArrayClass(Array<Int>::class) val ints: String
          @ArrayClass(Array<Array<String>>::class) val nested: String
          @ArrayClass(IntArray::class) val primitives: String
          @ArrayClass(Array<IntArray>::class) val nestedPrimitives: String

          @Provides @ArrayClass(Array<String>::class) fun strings(): String = "strings"
          @Provides @ArrayClass(Array<Int?>::class) fun ints(): String = "ints"
          @Provides @ArrayClass fun nested(): String = "nested"
          @Provides @ArrayClass(IntArray::class) fun primitives(): String = "primitives"
          @Provides @ArrayClass(Array<IntArray>::class) fun nestedPrimitives(): String = "nested primitives"
        }
        """,
      )

    assertTrue(result.diagnostics.joinToString { it.render() }, result.diagnostics.isEmpty())
  }

  fun testArrayClassMapKeysKeepComponentTypesAndDimensions() {
    module.addKotlinStdlibLibrary()
    val result =
      validate(
        """
        import kotlin.reflect.KClass

        @MapKey annotation class FirstClassKey(val value: KClass<*>)
        @MapKey annotation class SecondClassKey(val value: KClass<*>)

        @DependencyGraph interface AppGraph {
          val values: Map<KClass<*>, String>

          @Provides @IntoMap @FirstClassKey(Array<String>::class) fun strings(): String = "strings"
          @Provides @IntoMap @SecondClassKey(Array<Int>::class) fun ints(): String = "ints"
          @Provides @IntoMap @ClassKey(Array<Array<String>>::class) fun nested(): String = "nested"
        }
        """,
      )

    assertTrue(result.diagnostics.joinToString { it.render() }, result.diagnostics.isEmpty())
  }

  fun testArrayClassMapKeysIgnoreComponentNullability() {
    module.addKotlinStdlibLibrary()
    val result =
      validate(
        """
        import kotlin.reflect.KClass

        @MapKey annotation class ArrayKey(val value: KClass<*> = Array<Int?>::class)

        @DependencyGraph interface AppGraph {
          val values: Map<KClass<*>, String>

          @Provides @IntoMap @ArrayKey fun first(): String = "first"
          @Provides @IntoMap @ClassKey(Array<Int>::class) fun second(): String = "second"
        }
        """,
      )

    assertEquals(listOf(MetroDiagnosticId.DUPLICATE_MAP_KEYS), result.diagnostics.map { it.id })
  }

  fun testCyclicKotlinQualifierDefaultPreservesExplicitNestedArgument() {
    val file =
      myFixture.configureMetroFile(
        """
        @Qualifier annotation class Tag(val nested: Tag = Tag())

        @DependencyGraph interface AppGraph {
          @Tag(Tag()) val label: String
        }
        """,
      )
    val index = project.service<MetroResolutionService>().awaitIndex(file)
    val qualifier = checkNotNull(index.consumers.single().key.qualifier)
    assertEquals(
      "@Tag(nested = @Tag(nested = @Tag(nested = ...)))",
      qualifier.render(short = true),
    )
  }

  fun testCyclicJavaQualifierDefaultStopsAtRepeatedAnnotation() {
    myFixture.addFileToProject(
      "test/Tag.java",
      """
      package test;

      @dev.zacsweers.metro.Qualifier
      public @interface Tag {
        Tag nested() default @Tag;
      }
      """
        .trimIndent(),
    )
    val file =
      myFixture.configureMetroFile(
        """
        @DependencyGraph interface AppGraph {
          @Tag val label: String
        }
        """,
      )
    val index = project.service<MetroResolutionService>().awaitIndex(file)
    val qualifier = checkNotNull(index.consumers.single().key.qualifier)
    assertEquals("@Tag(nested = @Tag(nested = ...))", qualifier.render(short = true))
  }

  fun testNestedQualifierDefaultsMatchExplicitArguments() {
    module.addKotlinStdlibLibrary()
    val result =
      validate(
        """
        import kotlin.reflect.KClass

        class Options {
          enum class Mode { DEBUG, RELEASE }
          class Target
          annotation class Tag(val name: String, val version: Int = 1)
        }

        @Qualifier annotation class Route(
          val mode: Options.Mode = Options.Mode.DEBUG,
          val target: KClass<*> = Options.Target::class,
          val tags: Array<Options.Tag> = [Options.Tag("first"), Options.Tag("second")],
        )

        @DependencyGraph interface AppGraph {
          @Route(
            Options.Mode.DEBUG,
            Options.Target::class,
            [Options.Tag("first", 1), Options.Tag("second", 1)],
          )
          val endpoint: String

          @Provides @Route fun endpoint(): String = "main"
        }
        """,
      )

    assertTrue(result.diagnostics.joinToString { it.render() }, result.diagnostics.isEmpty())
  }

  fun testLibraryNestedQualifierDefaultsMatchExplicitArguments() {
    module.addKotlinStdlibLibrary()
    module.withMetroLibFixtureLibrary {
      val result =
        validate(
          """
          import libtest.LibOptions
          import libtest.LibRoute

          @DependencyGraph interface AppGraph {
            @LibRoute(
              LibOptions.Mode.DEBUG,
              LibOptions.Target::class,
              [LibOptions.Tag("first", 1), LibOptions.Tag("second", 1)],
            )
            val endpoint: String

            @Provides @LibRoute fun endpoint(): String = "main"
          }
          """,
        )

      assertTrue(result.diagnostics.joinToString { it.render() }, result.diagnostics.isEmpty())
    }
  }

  fun testDuplicateMapKeysSplitBetweenPropertiesAndGetters() {
    val result =
      validate(
        """
        @DependencyGraph
        interface AppGraph {
          val values: Map<String, Int>

          @Provides @IntoMap @get:StringKey("same") val first: Int get() = 1
          @Provides @get:IntoMap @StringKey("same") val second: Int get() = 2
        }
        """,
      )

    assertEquals(listOf(MetroDiagnosticId.DUPLICATE_MAP_KEYS), result.diagnostics.map { it.id })
  }

  fun testParentBindingOverrideWarnsUnderWarn() {
    val file =
      myFixture.configureMetroFile(extensionFixture("ParentBindingOverrideIsSilentByDefault"))
    project.setMetroOptions("parent-binding-override-severity" to "WARN")
    val result = validateResult(file, "ChildGraph").requireCompleted()

    val diagnostic = result.diagnostics.single()
    assertEquals(MetroDiagnosticId.PARENT_BINDING_OVERRIDE, diagnostic.id)
    assertEquals(MetroSeverity.WARNING, diagnostic.severity)
    assertEquals(
      "ChildGraph overrides String inherited from ParentGraph",
      diagnostic.diagnostic.title.toString(),
    )
    // The editor highlights related declarations, so only the child's declaration is related.
    val child = file.declarationsIncludingNested().klass("ChildGraph")
    assertEquals(
      listOf(child.declarations.function("provideString")),
      diagnostic.related.map { it.pointer.element },
    )
    val rendered = diagnostic.render()
    assertTrue(rendered, "Declared in ChildGraph" in rendered)
    assertTrue(rendered, "Inherited from ParentGraph" in rendered)
    assertTrue(rendered, "@GraphPrivate" in rendered)
  }

  /** Results are cached per index generation, so a new severity alone must refresh them. */
  fun testChangingTheOverrideSeverityRefreshesValidation() {
    val file =
      myFixture.configureMetroFile(extensionFixture("ParentBindingOverrideIsSilentByDefault"))
    fun validateChild() = validateResult(file, "ChildGraph").requireCompleted()

    val allowed = validateChild()
    assertTrue(allowed.diagnostics.joinToString { it.render() }, allowed.diagnostics.isEmpty())

    // Only the option changes. The source and the retained results stay as they are.
    project.setMetroOptions("parent-binding-override-severity" to "ERROR")

    assertEquals(
      listOf(MetroDiagnosticId.PARENT_BINDING_OVERRIDE),
      validateChild().diagnostics.map { it.id },
    )
  }

  /** GrandparentGraph and ChildGraph both declare String. The report names the nearest one. */
  fun testParentBindingOverrideNamesTheNearestAncestor() {
    val result =
      validateOverrides(
        extensionFixture("ParentBindingOverrideUsesNearestAncestor"),
        graphName = "GrandchildGraph",
      )

    val diagnostic = result.diagnostics.single()
    assertEquals(MetroDiagnosticId.PARENT_BINDING_OVERRIDE, diagnostic.id)
    assertEquals(
      "GrandchildGraph overrides String inherited from ChildGraph",
      diagnostic.diagnostic.title.toString(),
    )
  }

  /** A graph that declares nothing itself reports nothing for an ancestor's override. */
  fun testParentBindingOverrideIsReportedOnceInAChain() {
    val source = extensionFixture("ParentBindingOverrideReportedOnceInChain")
    val grandchild = validateOverrides(source, graphName = "GrandchildGraph")
    assertTrue(
      grandchild.diagnostics.joinToString { it.render() },
      grandchild.diagnostics.isEmpty(),
    )

    val child = validateOverrides(source)
    assertEquals(
      listOf("ChildGraph overrides String inherited from ParentGraph"),
      child.diagnostics.map { it.diagnostic.title.toString() },
    )
  }

  fun testOverrideOfParentFactoryProvidesInputIsReported() {
    val result = validateOverrides(extensionFixture("ParentBindingOverrideOfFactoryProvidesInput"))

    assertEquals(
      listOf("ChildGraph overrides String inherited from ParentGraph"),
      result.diagnostics.map { it.diagnostic.title.toString() },
    )
  }

  /** A child can override the included instance and the bindings it exposes. */
  fun testOverrideOfParentIncludesInputAndAccessorAreReported() {
    val result = validateOverrides(extensionFixture("ParentBindingOverrideOfIncludesAccessor"))

    assertEquals(
      listOf(
        "ChildGraph overrides String inherited from ParentGraph",
        "ChildGraph overrides StringDep inherited from ParentGraph",
      ),
      result.diagnostics.map { it.diagnostic.title.toString() }.sorted(),
    )
  }

  /** The compiler lets the child's binding win here, so there's no duplicate by default. */
  fun testChildProvidesWinsOverParentIncludesAccessorByDefault() {
    val result =
      validateOverrides(
        extensionFixture("ParentBindingOverrideOfIncludesAccessor"),
        severity = DiagnosticSeverity.NONE,
      )

    assertTrue(result.diagnostics.joinToString { it.render() }, result.diagnostics.isEmpty())
    val selected =
      result.bindings.asMap().values.single { it.typeKey.renderedType == "kotlin.String" }
    assertTrue(selected is KaBinding.Provided)
  }

  fun testParentOverrideExclusions() {
    for (fixture in
      listOf(
        "SharedSupertypeAndInjectorAreNotParentBindingOverrides",
        "SharedBindingContainerIsNotAParentBindingOverride",
        "GraphPrivateParentBindingIsNotAnOverride",
        "InjectClassesThatAreNotParentBindingOverrides",
      )) {
      val result = validateOverrides(extensionFixture(fixture))
      assertTrue(
        "$fixture: ${result.diagnostics.joinToString { it.render() }}",
        result.diagnostics.isEmpty(),
      )
    }
  }

  /** AppGraph owns Foo's scope, so it keeps the one Foo instance that ChildGraph replaces. */
  fun testOverrideOfScopedInjectClassIsReported() {
    val result =
      validateOverrides(
        """
        @SingleIn(AppScope::class) @Inject open class Foo

        @Inject class ChildFoo : Foo()

        @GraphExtension
        interface ChildGraph {
          val foo: Foo

          @Binds val ChildFoo.bind: Foo
        }

        @DependencyGraph(AppScope::class)
        interface AppGraph {
          val foo: Foo
          val child: ChildGraph
        }
        """,
      )

    val diagnostic = result.diagnostics.single()
    assertEquals(MetroDiagnosticId.PARENT_BINDING_OVERRIDE, diagnostic.id)
    assertEquals(MetroSeverity.ERROR, diagnostic.severity)
    assertEquals(
      "ChildGraph overrides Foo inherited from AppGraph",
      diagnostic.diagnostic.title.toString(),
    )
    // No graph declares the class, so the help note doesn't suggest @GraphPrivate.
    assertEquals(
      listOf("give one of the bindings a qualifier"),
      diagnostic.diagnostic.notes.map { it.text.toString() },
    )
    val rendered = diagnostic.render()
    assertTrue(rendered, "Inherited from AppGraph" in rendered)
    assertTrue(rendered, "Foo (injected class)" in rendered)
  }

  /** The child declares Box<String> without requesting a specialized constructor. */
  fun testUnrequestedOverrideOfScopedGenericClass() {
    val result =
      validateOverrides(
        """
        @SingleIn(AppScope::class) @Inject open class Box<T>
        @Inject class StringBox : Box<String>()

        @GraphExtension interface ChildGraph {
          @Binds val StringBox.bind: Box<String>
        }

        @DependencyGraph(AppScope::class) interface AppGraph { val child: ChildGraph }
        """,
      )

    assertEquals(
      "ChildGraph overrides Box<String> inherited from AppGraph",
      result.diagnostics.single().diagnostic.title.toString(),
    )
  }

  fun testStarProjectedClassIsNotAnInheritedConstructorBinding() {
    val result =
      validateOverrides(
        """
        @SingleIn(AppScope::class) @Inject class Box<T>

        @GraphExtension interface ChildGraph {
          @Provides fun box(): Box<*> = Box<String>()
        }

        @DependencyGraph(AppScope::class) interface AppGraph { val child: ChildGraph }
        """,
      )

    assertTrue(result.diagnostics.joinToString { it.render() }, result.diagnostics.isEmpty())
  }

  fun testParentOverrideOnlyListsTheWinningContribution() {
    myFixture.addFileToProject(
      "test/Preferred.kt",
      """
      package test
      import dev.zacsweers.metro.*
      @ContributesBinding(AppScope::class, priority = 100) @Inject class Preferred : Service
      """
        .trimIndent(),
    )

    val result =
      validateOverrides(
        """
        interface Service
        @ContributesBinding(AppScope::class) @Inject class Fallback : Service

        @GraphExtension interface ChildGraph {
          @Provides fun service(): Service = object : Service {}
        }

        @DependencyGraph(AppScope::class) interface AppGraph { val child: ChildGraph }
        """,
      )

    val diagnostic = result.diagnostics.single()
    assertEquals(MetroDiagnosticId.PARENT_BINDING_OVERRIDE, diagnostic.id)
    val rendered = diagnostic.render()
    assertTrue(rendered, "Preferred.kt" in rendered)
    assertEquals(1, rendered.lines().count { "(contributed binding)" in it })
  }

  /** Foo is scoped to AppGraph, two levels up. No ancestor requests it. */
  fun testOverrideOfScopedInjectClassNamesTheScopeOwner() {
    val result =
      validateOverrides(
        extensionFixture("ParentBindingOverrideOfScopedInjectClassUsesScopeOwner"),
        graphName = "GrandchildGraph",
      )

    assertEquals(
      listOf("GrandchildGraph overrides Foo inherited from AppGraph"),
      result.diagnostics.map { it.diagnostic.title.toString() },
    )
  }

  /** A provider, a factory input, and a contributed binding each replace a scoped class. */
  fun testEachDeclarationKindOverridesAScopedInjectClass() {
    val result =
      validateOverrides(
        """
        abstract class ChildScope

        @SingleIn(AppScope::class) @Inject open class Foo

        @SingleIn(AppScope::class) @Inject open class Bar

        @SingleIn(AppScope::class) @Inject open class Baz

        @ContributesBinding(ChildScope::class) @Inject class ChildBaz : Baz()

        @GraphExtension(ChildScope::class)
        interface ChildGraph {
          val foo: Foo
          val bar: Bar
          val baz: Baz

          @Provides fun provideFoo(): Foo = Foo()

          @GraphExtension.Factory
          interface Factory {
            fun create(@Provides bar: Bar): ChildGraph
          }
        }

        @DependencyGraph(AppScope::class)
        interface AppGraph {
          fun childGraphFactory(): ChildGraph.Factory
        }
        """,
      )

    assertEquals(
      setOf(
        "ChildGraph overrides Foo inherited from AppGraph",
        "ChildGraph overrides Bar inherited from AppGraph",
        "ChildGraph overrides Baz inherited from AppGraph",
      ),
      result.diagnostics.map { it.diagnostic.title.toString() }.toSet(),
    )
    assertEquals(3, result.diagnostics.size)
    for (diagnostic in result.diagnostics) {
      assertEquals(MetroDiagnosticId.PARENT_BINDING_OVERRIDE, diagnostic.id)
    }
  }

  /** ParentGraph's input wins over Foo's constructor there, so the report names the input. */
  fun testOverrideOfGraphInputForScopedInjectClassIsReportedAgainstTheInput() {
    val result =
      validateOverrides(extensionFixture("ParentBindingOverrideOfGraphInputForScopedInjectClass"))

    val diagnostic = result.diagnostics.single()
    assertEquals(
      "ChildGraph overrides Foo inherited from ParentGraph",
      diagnostic.diagnostic.title.toString(),
    )
    // The input is a declaration in ParentGraph, so @GraphPrivate can hide it.
    val notes = diagnostic.diagnostic.notes.map { it.text.toString() }
    assertTrue(notes.toString(), notes.any { "@GraphPrivate" in it })
    assertFalse(diagnostic.render(), "Foo (injected class)" in diagnostic.render())
  }

  /** A scoped class doesn't provide a nullable key or a key with another qualifier. */
  fun testOtherKeysOfAScopedInjectClassAreNotParentBindingOverrides() {
    val result =
      validateOverrides(
        """
        @Qualifier annotation class Chosen

        @SingleIn(AppScope::class) @Inject open class Foo

        @GraphExtension
        interface ChildGraph {
          @Chosen val chosen: Foo
          val nullable: Foo?

          @Provides @Chosen fun provideChosen(): Foo = Foo()

          @Provides fun provideNullable(): Foo? = null
        }

        @DependencyGraph(AppScope::class)
        interface AppGraph {
          val foo: Foo
          val child: ChildGraph
        }
        """,
      )

    assertTrue(result.diagnostics.joinToString { it.render() }, result.diagnostics.isEmpty())
  }

  fun testParameterlessBindsOverridesParentProvider() {
    val result =
      validateOverrides(
        """
      @Inject class Foo
      @GraphExtension interface ChildGraph { @Binds fun foo(): Foo }
      @DependencyGraph interface AppGraph {
        val child: ChildGraph
        @Provides fun foo(): Foo = Foo()
      }
      """,
      )
    assertEquals(
      listOf(MetroDiagnosticId.PARENT_BINDING_OVERRIDE),
      result.diagnostics.map { it.id },
    )
  }

  /** A parameter-less `@Binds` restates Foo's own binding, so it replaces nothing. */
  fun testParameterlessBindsOfScopedInjectClassIsNotAParentBindingOverride() {
    val result =
      validateOverrides(
        extensionFixture("ParameterlessBindsOfParentScopedInjectClassIsNotAParentBindingOverride"),
      )

    val ids = result.diagnostics.map { it.id }
    assertFalse(ids.toString(), MetroDiagnosticId.PARENT_BINDING_OVERRIDE in ids)
  }

  /** Generic providers stay under the derived binding checks. */
  fun testGenericProvidersAreNotParentBindingOverrides() {
    project.setMetroOptions(
      "parent-binding-override-severity" to "ERROR",
      "enable-derived-bindings" to "true",
    )
    val result =
      validate(
        """
        class Box<T>

        @GraphExtension
        interface ChildGraph {
          val box: Box<String>

          @Provides fun <T> childBox(): Box<T> = Box()
        }

        @DependencyGraph
        interface AppGraph {
          val child: ChildGraph

          @Provides fun <T> parentBox(): Box<T> = Box()
        }
        """,
        graphName = "ChildGraph",
      )

    assertFalse(
      result.diagnostics.joinToString { it.render() },
      result.diagnostics.any { it.id == MetroDiagnosticId.PARENT_BINDING_OVERRIDE },
    )
  }

  /** A dynamic graph's replacement isn't an inherited binding that the child overrides. */
  fun testDynamicGraphBindingIsNotAParentBindingOverride() {
    project.setMetroOptions("parent-binding-override-severity" to "ERROR")
    val file =
      myFixture.configureMetroFile(extensionFixture("DynamicGraphParentBindingIsNotAnOverride"))
    val index = project.service<MetroResolutionService>().awaitIndex(file)
    val graph = index.graphs.single { it.name == "ChildGraph" }
    val dynamicContext = index.contextsFor(graph).single { it.dynamicGraph != null }
    val result =
      project
        .service<MetroGraphValidationService>()
        .validate(file, dynamicContext)
        .requireCompleted()

    assertFalse(
      result.diagnostics.joinToString { it.render() },
      result.diagnostics.any { it.id == MetroDiagnosticId.PARENT_BINDING_OVERRIDE },
    )
  }

  /** Map entries can't be overridden, so a repeated key is a duplicate at every severity. */
  fun testMapEntryWithAnInheritedKeyIsADuplicateMapKeyAtEverySeverity() {
    for (severity in
      listOf(DiagnosticSeverity.NONE, DiagnosticSeverity.WARN, DiagnosticSeverity.ERROR)) {
      val result =
        validateOverrides(
          """
          @GraphExtension
          interface ChildGraph {
            val values: Map<String, String>

            @Provides @IntoMap @StringKey("same") fun childValue(): String = "child"
          }

          @DependencyGraph
          interface AppGraph {
            val child: ChildGraph

            @Provides @IntoMap @StringKey("same") fun parentValue(): String = "parent"
          }
          """,
          severity = severity,
        )

      val diagnostic = result.diagnostics.single()
      assertEquals("$severity", MetroDiagnosticId.DUPLICATE_MAP_KEYS, diagnostic.id)
      assertEquals("$severity", 2, diagnostic.related.size)
    }
  }

  fun testDuplicateMapKeysAreReported() {
    val result =
      validate(
        """

        interface Service

        interface HandlerProviders {
          @Provides @IntoMap @StringKey("a") fun handlerA(): Service = object : Service {}
          @Provides @IntoMap @StringKey("a") fun handlerB(): Service = object : Service {}
        }

        @DependencyGraph(bindingContainers = [HandlerProviders::class])
        interface AppGraph {
          val handlers: Map<String, Service>
        }
        """,
      )
    assertEquals(listOf(MetroDiagnosticId.DUPLICATE_MAP_KEYS), result.diagnostics.map { it.id })
    val diagnostic = result.diagnostics.single()
    assertTrue(diagnostic.render(), "same map key" in diagnostic.render())
    assertEquals(2, diagnostic.related.size)
    assertTrue(diagnostic.stack.isNotEmpty())
  }

  fun testDuplicateMapKeysFollowSourceOrderAcrossFiles() {
    myFixture.addFileToProject(
      "ZProviders.kt",
      """
      package test
      import dev.zacsweers.metro.*

      @BindingContainer interface Providers {
        @Provides @IntoMap @StringKey("same") fun fromContainer(): Int = 2
      }
      """
        .trimIndent(),
    )
    val result =
      validate(
        """
        @MapKey annotation class RouteKey(val path: String)

        @DependencyGraph(bindingContainers = [Providers::class])
        interface AppGraph {
          val values: Map<String, Int>
          @Provides @IntoMap @RouteKey("same") fun fromGraph(): Int = 1
        }
        """,
      )

    val diagnostic = result.diagnostics.single()
    assertEquals(MetroDiagnosticId.DUPLICATE_MAP_KEYS, diagnostic.id)
    val locations =
      diagnostic.diagnostic.sections.filterIsInstance<DiagnosticSection.Locations>().single()
    assertEquals(
      listOf("Test.kt", "ZProviders.kt"),
      locations.items.map { it.location?.substringBefore(':') },
    )
    assertTrue(locations.header.toString(), "RouteKey" in locations.header.toString())
    assertEquals(
      listOf("fromGraph", "fromContainer"),
      diagnostic.related.map { (it.pointer.element as? KtDeclaration)?.name },
    )
  }

  fun testDifferentMapKeyAnnotationsWithEqualUnwrappedValuesAreDuplicates() {
    val result =
      validate(
        """
        @MapKey annotation class RouteKey(val path: String = "same")

        @DependencyGraph interface AppGraph {
          val values: Map<String, Int>
          @Provides @IntoMap @StringKey("same") fun first(): Int = 1
          @Provides @IntoMap @RouteKey fun second(): Int = 2
        }
        """,
      )

    val diagnostic = result.diagnostics.single()
    assertEquals(MetroDiagnosticId.DUPLICATE_MAP_KEYS, diagnostic.id)
    val rendered = diagnostic.render()
    assertTrue(rendered, "StringKey" in rendered)
    assertTrue(rendered, "RouteKey" in rendered)
    assertTrue(
      rendered,
      diagnostic.diagnostic.notes.any { "unwrapValue = true" in it.text.toString() },
    )
  }

  fun testWrappedMapKeysCompareAllAnnotationArguments() {
    val result =
      validate(
        """
        @MapKey(unwrapValue = false) annotation class RouteKey(val path: String, val version: Int)

        @DependencyGraph interface AppGraph {
          val values: Map<RouteKey, Int>
          @Provides @IntoMap @RouteKey("same", 1) fun first(): Int = 1
          @Provides @IntoMap @RouteKey("same", 2) fun second(): Int = 2
        }
        """,
      )

    assertTrue(result.diagnostics.joinToString { it.render() }, result.diagnostics.isEmpty())
  }

  fun testMapPriorityPreventsDuplicateMapKeyDiagnostic() {
    project.setMetroOptions("custom-into-map" to "test/PrioritizedMapContribution")

    val result =
      validate(
        """
        import kotlin.reflect.KClass

        annotation class PrioritizedMapContribution(val scope: KClass<*>, val priority: Int)

        interface Service

        @Inject @StringKey("same")
        @PrioritizedMapContribution(AppScope::class, priority = 10)
        class LowerService : Service

        @Inject @StringKey("same")
        @PrioritizedMapContribution(AppScope::class, priority = 100)
        class HigherService : Service

        @Inject @StringKey("other")
        @PrioritizedMapContribution(AppScope::class, priority = 1)
        class OtherService : Service

        @DependencyGraph(AppScope::class)
        interface AppGraph {
          val services: Map<String, Service>
        }
        """,
      )

    assertTrue(result.diagnostics.joinToString { it.render() }, result.diagnostics.isEmpty())
    assertEquals(
      setOf("HigherService", "OtherService"),
      result.bindings.asMap().values.mapNotNullTo(mutableSetOf()) { binding ->
        binding.implementationName.takeIf { binding.mapKeyValue != null }
      },
    )
  }

  fun testEqualMapContributionPrioritiesStillReportDuplicateMapKeys() {
    project.setMetroOptions("custom-into-map" to "test/PrioritizedMapContribution")

    val result =
      validate(
        """
        import kotlin.reflect.KClass

        annotation class PrioritizedMapContribution(val scope: KClass<*>, val priority: Int)

        interface Service

        @Inject @StringKey("same")
        @PrioritizedMapContribution(AppScope::class, priority = 100)
        class FirstService : Service

        @Inject @StringKey("same")
        @PrioritizedMapContribution(AppScope::class, priority = 100)
        class SecondService : Service

        @DependencyGraph(AppScope::class)
        interface AppGraph {
          val services: Map<String, Service>
        }
        """,
      )

    assertEquals(listOf(MetroDiagnosticId.DUPLICATE_MAP_KEYS), result.diagnostics.map { it.id })
    assertEquals(2, result.diagnostics.single().related.size)
  }

  fun testParentScopedMapContributionKeepsItsMapKeyWhenDelegated() {
    val result =
      validate(
        """
        @GraphExtension
        interface ChildGraph {
          val values: Map<String, String>

          @Provides @IntoMap @StringKey("same")
          fun childValue(): String = "child"
        }

        @DependencyGraph(AppScope::class)
        interface AppGraph {
          val child: ChildGraph

          @Provides @IntoMap @StringKey("same") @SingleIn(AppScope::class)
          fun parentValue(): String = "parent"
        }
        """,
        graphName = "ChildGraph",
      )

    assertEquals(listOf(MetroDiagnosticId.DUPLICATE_MAP_KEYS), result.diagnostics.map { it.id })
  }

  fun testParentAndChildShareScopedMapElementKeys() {
    val file =
      myFixture.configureMetroFile(
        """
        @GraphExtension interface ChildGraph {
          val values: Map<String, String>
          @Provides @IntoMap @StringKey("child") fun childValue(): String = "child"
        }

        @DependencyGraph(AppScope::class)
        interface AppGraph {
          val child: ChildGraph
          val values: Map<String, String>
          @Provides @IntoMap @StringKey("first") @SingleIn(AppScope::class) fun first(): String = "first"
          @Provides @IntoMap @StringKey("second") @SingleIn(AppScope::class) fun second(): String = "second"
        }
        """,
      )
    val index = project.service<MetroResolutionService>().awaitIndex(file)
    val graph = index.graphs.single { it.name == "AppGraph" }
    val [child, parent] =
      project.service<MetroGraphValidationService>().validateWithExtensions(file, graph).map {
        val result = it.requireCompleted()
        assertTrue(
          result.diagnostics.joinToString { d -> d.render() },
          result.diagnostics.isEmpty(),
        )
        result
      }
    val parentMap =
      parent.bindings.asMap().values.filterIsInstance<KaBinding.Multibinding>().single()
    val childMap = child.bindings.asMap().values.filterIsInstance<KaBinding.Multibinding>().single()
    assertEquals(2, parentMap.sourceBindings.size)
    assertEquals(3, childMap.sourceBindings.size)
    assertEquals(parentMap.sourceBindings.toSet(), child.parentReservations.keys)
    for (key in parentMap.sourceBindings) {
      assertTrue(key in childMap.sourceBindings)
      assertSame(parent.bindings[key]!!.pointer.element, child.bindings[key]!!.pointer.element)
    }
  }

  fun testSetElementIdsDistinguishOverloadedGettersWithCollidingReceiverHashes() {
    val result =
      validate(
        """
        interface Service
        @Inject class Aa : Service
        @Inject class BB : Service

        @DependencyGraph interface AppGraph {
          val services: Set<Service>
          @Binds @IntoSet val Aa.bind: Service
          @Binds @IntoSet val BB.bind: Service
          @Binds @IntoSet fun Aa.bind(): Service
        }
        """,
      )
    assertTrue(result.diagnostics.joinToString { it.render() }, result.diagnostics.isEmpty())

    val services =
      result.bindings.asMap().values.filterIsInstance<KaBinding.Multibinding>().single()
    val ids =
      services.sourceBindings.map { key ->
        val qualifier = checkNotNull(key.qualifier)
        assertEquals(MetroClassIds.multibindingElement, qualifier.classId)
        val argument = qualifier.arguments.single { it.first.asString() == "elementId" }
        (argument.second as KaAnnotationValueSnapshot.Literal).value as String
      }
    // All three hashes collide. The receiver and declaration kind distinguish the elements.
    assertEquals(1, ids.map { it.substringBefore('#').toInt() }.distinct().size)
    assertEquals(
      setOf(
        "val test.AppGraph.bind(test/AppGraph,test/Aa): test/Service",
        "val test.AppGraph.bind(test/AppGraph,test/BB): test/Service",
        "test.AppGraph.bind(test/AppGraph,test/Aa): test/Service",
      ),
      ids.map { it.substringAfter('#') }.toSet(),
    )
  }

  fun testEmptyMultibindingIsReported() {
    val result =
      validate(
        """

        interface Service

        interface Declarations {
          @Multibinds fun services(): Set<Service>
        }

        @DependencyGraph(bindingContainers = [Declarations::class])
        interface AppGraph {
          val services: Set<Service>
        }
        """,
      )
    assertEquals(listOf(MetroDiagnosticId.EMPTY_MULTIBINDING), result.diagnostics.map { it.id })
  }

  fun testEmptyMultibindingAllowedWhenDeclared() {
    val result =
      validate(
        """

        interface Service

        interface Declarations {
          @Multibinds(allowEmpty = true) fun services(): Set<Service>
        }

        @DependencyGraph(bindingContainers = [Declarations::class])
        interface AppGraph {
          val services: Set<Service>
        }
        """,
      )
    assertTrue(result.diagnostics.joinToString { it.render() }, result.diagnostics.isEmpty())
  }

  fun testMultibindingConflictWithWholeSetOrMapInOneGraph() {
    val result =
      validate(
        """
        @DependencyGraph
        interface AppGraph {
          val strings: Set<String>
          val ints: Map<String, Int>

          @Provides fun provideStrings(): Set<String> = setOf("whole")
          @Provides @IntoSet fun provideString(): String = "a"

          @Provides fun provideInts(): Map<String, Int> = mapOf("whole" to 1)
          @Provides @IntoMap @StringKey("a") fun provideInt(): Int = 2
        }
        """,
      )

    assertEquals(
      listOf(MetroDiagnosticId.MULTIBINDING_CONFLICT, MetroDiagnosticId.MULTIBINDING_CONFLICT),
      result.diagnostics.map { it.id },
    )
    // The whole binding and the contribution ride along for navigation.
    assertEquals(listOf(2, 2), result.diagnostics.map { it.related.size })
  }

  fun testMultibindingConflictWithWrappedRequests() {
    module.addKotlinStdlibLibrary()
    val result =
      validate(
        """
        @DependencyGraph
        interface AppGraph {
          val strings: () -> Set<String>
          val ints: () -> Map<String, () -> Int>
          val longs: Lazy<Set<Long>>

          @Provides fun provideStrings(): Set<String> = setOf("whole")
          @Provides @IntoSet fun provideString(): String = "a"

          @Provides fun provideInts(): Map<String, () -> Int> = mapOf("whole" to { 1 })
          @Provides @IntoMap @StringKey("a") fun provideInt(): Int = 2

          @Provides fun provideLongs(): Set<Long> = setOf(1L)
          @Provides @IntoSet fun provideLong(): Long = 2L
        }
        """,
      )

    assertEquals(
      result.diagnostics.joinToString { it.render() },
      List(3) { MetroDiagnosticId.MULTIBINDING_CONFLICT },
      result.diagnostics.map { it.id },
    )
  }

  /** A provider-map request can't use a plain direct map, so it uses the multibinding instead. */
  fun testProviderMapRequestOverPlainDirectMapIsNotAConflict() {
    val result =
      validate(
        """
        @DependencyGraph
        interface AppGraph {
          val ints: Map<String, () -> Int>

          @Provides fun provideInts(): Map<String, Int> = mapOf("whole" to 1)
          @Provides @IntoMap @StringKey("a") fun provideInt(): Int = 2
        }
        """,
      )

    val ids = result.diagnostics.map { it.id }
    assertFalse(ids.toString(), MetroDiagnosticId.MULTIBINDING_CONFLICT in ids)
  }

  fun testMultibindingConflictWithMultibindsDeclaration() {
    val result =
      validate(
        """
        @DependencyGraph
        interface AppGraph {
          @Multibinds(allowEmpty = true) val strings: Set<String>

          @Provides fun provideStrings(): Set<String> = setOf("whole")
        }
        """,
      )

    val diagnostic = result.diagnostics.single()
    assertEquals(MetroDiagnosticId.MULTIBINDING_CONFLICT, diagnostic.id)
    assertEquals(1, diagnostic.related.filterIsInstance<KaBinding.Multibinding>().size)
  }

  fun testMultibindingConflictWithIncludedAccessor() {
    val result =
      validate(
        """
        interface Dependencies {
          val strings: Set<String>
        }

        @DependencyGraph
        interface AppGraph {
          val strings: Set<String>

          @Provides @IntoSet fun provideString(): String = "a"

          @DependencyGraph.Factory
          fun interface Factory {
            fun create(@Includes dependencies: Dependencies): AppGraph
          }
        }
        """,
      )

    assertEquals(
      listOf(MetroDiagnosticId.MULTIBINDING_CONFLICT),
      result.diagnostics.map { it.id },
    )
  }

  /** A child's contribution adds to a collection, so it can't replace the parent's whole set. */
  fun testMultibindingConflictWithParentWholeSetAndChildContribution() {
    val result =
      validate(
        """
        @GraphExtension
        interface ChildGraph {
          val strings: Set<String>

          @Provides @IntoSet fun provideChild(): String = "child"
        }

        @DependencyGraph
        interface AppGraph {
          val child: ChildGraph

          @Provides fun provideStrings(): Set<String> = setOf("parent")
        }
        """,
        graphName = "ChildGraph",
      )

    assertEquals(
      listOf(MetroDiagnosticId.MULTIBINDING_CONFLICT),
      result.diagnostics.map { it.id },
    )
  }

  /** A child's whole set replaces every kind of parent contribution, like other parent bindings. */
  fun testChildWholeSetReplacesParentContributions() {
    val result =
      validate(
        """
        interface Service

        @Inject @ContributesIntoSet(AppScope::class) class ContributedService : Service

        @Inject class BoundService : Service

        @GraphExtension
        interface ChildGraph {
          val strings: Set<String>
          val services: Set<Service>

          @Provides fun provideStrings(): Set<String> = setOf("child")
          @Provides fun provideServices(): Set<Service> = emptySet()
        }

        @DependencyGraph(AppScope::class)
        interface AppGraph {
          val child: ChildGraph

          @Multibinds(allowEmpty = true) val strings: Set<String>

          @Provides @IntoSet fun provideParent(): String = "parent"
          @Provides @IntoSet @SingleIn(AppScope::class) fun provideScoped(): String = "scoped"
          @Binds @IntoSet val BoundService.bind: Service
        }
        """,
        graphName = "ChildGraph",
      )

    assertTrue(result.diagnostics.joinToString { it.render() }, result.diagnostics.isEmpty())
  }

  /** A child's own contributions still conflict with its own whole set. */
  fun testMultibindingConflictListsOnlyTheChildContributions() {
    val result =
      validate(
        """
        @GraphExtension
        interface ChildGraph {
          val strings: Set<String>

          @Provides fun provideStrings(): Set<String> = setOf("child")
          @Provides @IntoSet fun provideChild(): String = "child"
        }

        @DependencyGraph
        interface AppGraph {
          val child: ChildGraph

          @Provides @IntoSet fun provideParent(): String = "parent"
        }
        """,
        graphName = "ChildGraph",
      )

    val diagnostic = result.diagnostics.single()
    assertEquals(MetroDiagnosticId.MULTIBINDING_CONFLICT, diagnostic.id)
    assertEquals(2, diagnostic.related.size)
    assertFalse(diagnostic.render(), "provideParent" in diagnostic.render())
  }

  fun testMiddleWholeSetReplacesRootContributionsForLeaf() {
    val result =
      validate(
        """
        @GraphExtension
        interface LeafGraph {
          val strings: Set<String>
        }

        @GraphExtension
        interface MiddleGraph {
          val leaf: LeafGraph

          @Provides fun provideStrings(): Set<String> = setOf("middle")
        }

        @DependencyGraph
        interface AppGraph {
          val middle: MiddleGraph

          @Provides @IntoSet fun provideRoot(): String = "root"
        }
        """,
        graphName = "LeafGraph",
      )

    assertTrue(result.diagnostics.joinToString { it.render() }, result.diagnostics.isEmpty())
  }

  fun testConflictingMultibindsAllowEmpty() {
    val result =
      validate(
        """

        interface Service

        @BindingContainer
        interface StrictDeclarations {
          @Multibinds fun services(): Set<Service>
        }

        @BindingContainer
        interface EmptyDeclarations {
          @Multibinds(allowEmpty = true) fun services(): Set<Service>
        }

        @DependencyGraph(
          bindingContainers = [StrictDeclarations::class, EmptyDeclarations::class]
        )
        interface AppGraph {
          val services: Set<Service>
        }
        """,
      )
    val diagnostic = result.diagnostics.single()
    assertEquals(MetroDiagnosticId.MULTIBINDING_CONFLICT, diagnostic.id)
    assertTrue(diagnostic.render().contains("allowEmpty"))
    assertEquals(2, diagnostic.related.filterIsInstance<KaBinding.Multibinding>().size)
  }

  fun testMatchingMultibindsDeclarationsAllowEmpty() {
    val result =
      validate(
        """
        @BindingContainer
        interface Defaults {
          @Multibinds(allowEmpty = true) fun counts(): Map<String, Int>
        }

        @DependencyGraph(bindingContainers = [Defaults::class])
        interface AppGraph {
          @Multibinds(allowEmpty = true) val counts: Map<String, Int>
        }
        """,
      )

    assertTrue(result.diagnostics.joinToString { it.render() }, result.diagnostics.isEmpty())
  }

  fun testDaggerMultibindsConflictsWithRequiredMetroMultibinds() {
    project.setMetroOptions(
      "enable-dagger-runtime-interop" to "true",
      "custom-multibinds" to "dagger.multibindings/Multibinds",
    )
    myFixture.addFileToProject(
      "dagger/multibindings/Multibinds.kt",
      "package dagger.multibindings\nannotation class Multibinds",
    )
    val result =
      validate(
        """
        @BindingContainer
        interface Defaults {
          @dagger.multibindings.Multibinds fun counts(): Map<String, Int>
        }

        @DependencyGraph(bindingContainers = [Defaults::class])
        interface AppGraph {
          @Multibinds val counts: Map<String, Int>
        }
        """,
      )

    assertEquals(MetroDiagnosticId.MULTIBINDING_CONFLICT, result.diagnostics.single().id)
  }

  fun testOptionalBindingTraversesPresentDependencyAndAllowsAbsentDependency() {
    project.setMetroOptions("enable-dagger-runtime-interop" to "true")
    myFixture.addFileToProject(
      "dagger/BindsOptionalOf.kt",
      """
      package dagger

      annotation class BindsOptionalOf
      """
        .trimIndent(),
    )
    // The light test fixture's mock JDK lacks java.util.Optional.
    myFixture.addFileToProject(
      "java/util/Optional.kt",
      """
      package java.util

      class Optional<T>
      """
        .trimIndent(),
    )
    val result =
      validate(
        """
        import dagger.BindsOptionalOf
        import java.util.Optional

        interface PresentService
        interface MissingService

        @Inject class RealPresentService : PresentService

        @BindingContainer
        interface OptionalBindings {
          @Binds fun bindPresent(impl: RealPresentService): PresentService
          @BindsOptionalOf fun optionalPresent(): PresentService
          @BindsOptionalOf fun optionalMissing(): MissingService
        }

        @DependencyGraph(bindingContainers = [OptionalBindings::class])
        interface AppGraph {
          val present: Optional<PresentService>
          val missing: Optional<MissingService>
        }
        """,
      )

    assertTrue(result.diagnostics.joinToString { it.render() }, result.diagnostics.isEmpty())
    assertTrue(result.topology!!.sortedKeys.any { it.renderedType == "test.PresentService" })
  }

  fun testScopeFilteredCandidateReportsIncompatibleScope() {
    val result =
      validate(
        """

        interface Api

        interface ApiProviders {
          @Provides @SingleIn(AppScope::class) fun provideApi(): Api = object : Api {}
        }

        @DependencyGraph(bindingContainers = [ApiProviders::class])
        interface AppGraph {
          val api: Api
        }
        """,
      )
    val diagnostic = result.diagnostics.single()
    assertEquals(MetroDiagnosticId.INCOMPATIBLY_SCOPED_BINDINGS, diagnostic.id)
    assertTrue(diagnostic.render(), "may not reference scoped bindings" in diagnostic.render())
  }

  fun testAssistedClassGraphRequestIsRejected() {
    val result =
      validate(
        """

        @AssistedInject class Widget(@Assisted val id: String)

        @AssistedFactory
        interface WidgetFactory {
          fun create(id: String): Widget
        }

        @DependencyGraph
        interface AppGraph {
          val widget: Widget
        }
        """,
      )
    val diagnostic = result.diagnostics.single()
    assertEquals(MetroDiagnosticId.INVALID_BINDING, diagnostic.id)
    assertTrue(diagnostic.render(), "uses assisted injection" in diagnostic.render())
    assertTrue(
      diagnostic.render(),
      "inject a corresponding @AssistedFactory" in diagnostic.render(),
    )
  }

  fun testImplicitAssistedFactoryMembersValidate() {
    val result =
      validate(
        """
        @Inject class ApiService
        @Inject class Logger
        class UserToken

        @AssistedInject
        class LoginScreen(val api: ApiService, @Assisted val token: UserToken) {
          @Inject lateinit var logger: Logger
        }

        @AssistedInject class Clock(val api: ApiService)

        @DependencyGraph
        interface AppGraph {
          fun createLoginScreen(token: UserToken): LoginScreen
          val clock: Clock
          fun newClock(): Clock
        }
        """,
      )

    assertTrue(result.diagnostics.joinToString { it.render() }, result.diagnostics.isEmpty())
    val keys = result.topology!!.sortedKeys.map { it.renderedType }
    assertTrue(keys.toString(), "test.ApiService" in keys)
    assertTrue(keys.toString(), "test.Logger" in keys)
    // The members create their targets, so the assisted classes aren't bindings.
    assertFalse(keys.toString(), "test.LoginScreen" in keys)
    assertFalse(keys.toString(), "test.Clock" in keys)
  }

  fun testImplicitAssistedFactoryMissingDependencyIsReportedAtMember() {
    val result =
      validate(
        """
        interface ApiService
        class UserToken

        @AssistedInject
        class LoginScreen(val api: ApiService, @Assisted val token: UserToken)

        @DependencyGraph
        interface AppGraph {
          fun createLoginScreen(token: UserToken): LoginScreen
        }
        """,
      )

    val diagnostic = result.diagnostics.single()
    assertEquals(MetroDiagnosticId.MISSING_BINDING, diagnostic.id)
    val rendered = diagnostic.render()
    assertTrue(rendered, "No binding found for ApiService" in rendered)
    assertTrue(rendered, "is requested at test.AppGraph.createLoginScreen" in rendered)
    val anchor = diagnostic.stack.first().pointer?.element as? KtNamedFunction
    assertEquals("createLoginScreen", anchor?.name)
  }

  fun testInheritedAndContributedImplicitAssistedFactoryMembersRequestDependencies() {
    val result =
      validate(
        """
        interface ApiService
        interface Database
        class UserToken

        @AssistedInject
        class LoginScreen(val api: ApiService, @Assisted val token: UserToken)

        @AssistedInject class Clock(val database: Database)

        interface ScreenFactories {
          fun createLoginScreen(token: UserToken): LoginScreen
        }

        @ContributesTo(AppScope::class)
        interface ClockFactories {
          val clock: Clock
        }

        @DependencyGraph(AppScope::class)
        interface AppGraph : ScreenFactories
        """,
      )

    val rendered = result.diagnostics.map { it.render() }
    assertEquals(
      rendered.toString(),
      listOf(MetroDiagnosticId.MISSING_BINDING, MetroDiagnosticId.MISSING_BINDING),
      result.diagnostics.map { it.id },
    )
    assertTrue(rendered.toString(), rendered.any { "No binding found for ApiService" in it })
    assertTrue(rendered.toString(), rendered.any { "No binding found for Database" in it })
  }

  fun testIncludedGraphImplicitAssistedFactoryIsNotABinding() {
    module.addKotlinStdlibLibrary()
    val result =
      validate(
        """
        @Inject class ApiService

        @AssistedInject class Clock(val api: ApiService)

        @DependencyGraph
        interface LibGraph {
          val clock: Clock
        }

        @DependencyGraph
        interface AppGraph {
          val clockProvider: () -> Clock

          @DependencyGraph.Factory
          fun interface Factory {
            fun create(@Includes libGraph: LibGraph): AppGraph
          }
        }
        """,
      )

    // LibGraph creates a new Clock on each call, so AppGraph requests the assisted class itself.
    val diagnostic = result.diagnostics.single()
    assertEquals(MetroDiagnosticId.INVALID_BINDING, diagnostic.id)
    val index = project.service<MetroResolutionService>().awaitIndex(myFixture.file as KtFile)
    val app = index.graphs.single { it.name == "AppGraph" }
    val context = checkNotNull(index.queryContext(index.contextsFor(app).single()))
    val clockAccessors =
      index.bindingsInContext(context).filter {
        it is KaBinding.GraphDependency && it.typeKey.renderedType == "test.Clock"
      }
    assertTrue(clockAccessors.toString(), clockAccessors.isEmpty())
  }

  fun testSuppliedInstanceTakesPrecedenceOverImplicitAssistedFactory() {
    val source =
      """
      interface Api
      @AssistedInject class Clock(val api: Api)
      interface Accessor { val clock: Clock }

      @DependencyGraph interface Library : Accessor {
        @DependencyGraph.Factory interface Factory { fun create(@Provides clock: Clock): Library }
      }

      @DependencyGraph interface AppGraph : Accessor {
        @DependencyGraph.Factory interface Factory { fun create(@Includes library: Library): AppGraph }
      }
      """

    // Creating Clock would require an Api binding in each graph.
    assertNoDiagnostics(validateEachContext(source, "Library"))
    assertNoDiagnostics(validateEachContext(source, "AppGraph"))
  }

  fun testBinaryIncludedGraphExportsItsSuppliedAssistedInstance() {
    module.withMetroLibFixtureLibrary {
      val result =
        validate(
          """
        import libtest.LibClock
        import libtest.LibClockGraph

        @DependencyGraph interface AppGraph {
          val clock: LibClock

          @DependencyGraph.Factory interface Factory {
            fun create(@Includes library: LibClockGraph): AppGraph
          }
        }
        """,
        )

      assertTrue(result.diagnostics.joinToString { it.render() }, result.diagnostics.isEmpty())
      assertTrue(
        result.bindings.asMap().values.any {
          it is KaBinding.GraphDependency && it.typeKey.renderedType == "libtest.LibClock"
        },
      )
    }
  }

  fun testQualifiedAssistedAccessorStaysOrdinaryAccessor() {
    val result =
      validate(
        """

        @AssistedInject class Widget(@Assisted val id: String)

        @AssistedFactory
        interface WidgetFactory {
          fun create(id: String): Widget
        }

        @DependencyGraph
        interface AppGraph {
          @Named("default") val widget: Widget

          @Provides
          @Named("default")
          fun provideWidget(factory: WidgetFactory): Widget = factory.create("default")
        }
        """,
      )

    assertTrue(result.diagnostics.joinToString { it.render() }, result.diagnostics.isEmpty())
    val keys = result.topology!!.sortedKeys.map { it.render(short = false) }
    assertTrue(keys.toString(), keys.any { "Named" in it && "test.Widget" in it })
  }

  fun testAssistedClassProviderAccessorIsStillRejected() {
    val result =
      validate(
        """

        @AssistedInject class Widget(@Assisted val id: String)

        @AssistedFactory
        interface WidgetFactory {
          fun create(id: String): Widget
        }

        @DependencyGraph
        interface AppGraph {
          val widget: Provider<Widget>
        }
        """,
      )
    val diagnostic = result.diagnostics.single()
    assertEquals(MetroDiagnosticId.INVALID_BINDING, diagnostic.id)
    assertTrue(diagnostic.render(), "uses assisted injection" in diagnostic.render())
  }

  fun testAssistedClassDependencyIsRejected() {
    val result =
      validate(
        """

        @AssistedInject class Widget(@Assisted val id: String)

        @AssistedFactory
        interface WidgetFactory {
          fun create(id: String): Widget
        }

        @Inject class Screen(val widget: Widget)

        @DependencyGraph
        interface AppGraph {
          val screen: Screen
        }
        """,
      )
    val diagnostic = result.diagnostics.single()
    assertEquals(MetroDiagnosticId.INVALID_BINDING, diagnostic.id)
    assertTrue(diagnostic.render(), "uses assisted injection" in diagnostic.render())
    assertTrue(diagnostic.render(), "Screen" in diagnostic.render())
  }

  fun testLazyAssistedFactoryReportsEachGraphAccessor() {
    module.addKotlinStdlibLibrary()
    val result =
      validate(
        """
        @AssistedInject
        class Widget(@Assisted val id: String) {
          @AssistedFactory
          interface Factory {
            fun create(id: String): Widget
          }
        }

        @DependencyGraph
        interface AppGraph {
          val propertyFactory: Lazy<Widget.Factory>

          fun functionFactory(): Lazy<Widget.Factory>
        }
        """,
      )

    assertEquals(
      listOf(MetroDiagnosticId.INVALID_BINDING, MetroDiagnosticId.INVALID_BINDING),
      result.diagnostics.map { it.id },
    )
    assertTrue(
      result.diagnostics.all {
        "does not support injecting Lazy<Factory>" in it.render()
      },
    )
    assertEquals(2, result.diagnostics.map { it.stack.first().pointer }.distinct().size)
  }

  fun testLazyAssistedFactoryConstructorDependencyIsRejected() {
    module.addKotlinStdlibLibrary()
    val result =
      validate(
        """
        @AssistedInject
        class Widget(@Assisted val id: String) {
          @AssistedFactory
          interface Factory {
            fun create(id: String): Widget
          }
        }

        @Inject class Consumer(val factory: Lazy<Widget.Factory>)

        @DependencyGraph
        interface AppGraph {
          val consumer: Consumer
        }
        """,
      )

    val diagnostic = result.diagnostics.single()
    assertEquals(MetroDiagnosticId.INVALID_BINDING, diagnostic.id)
    assertTrue(diagnostic.render(), "Widget.Factory" in diagnostic.render())
  }

  fun testQualifiedLazyAssistedFactoryDependencyIsRejectedBeforeMissingBinding() {
    module.addKotlinStdlibLibrary()
    val result =
      validate(
        """
        @Qualifier annotation class Chosen

        @AssistedInject
        class Widget(@Assisted val id: String) {
          @AssistedFactory
          interface Factory {
            fun create(id: String): Widget
          }
        }

        @Inject class Consumer(@Chosen val factory: Lazy<Widget.Factory>)

        @DependencyGraph
        interface AppGraph {
          val consumer: Consumer
        }
        """,
      )

    assertEquals(MetroDiagnosticId.INVALID_BINDING, result.diagnostics.first().id)
  }

  fun testEachSameKeyLazyFactoryConstructorParameterIsRejected() {
    module.addKotlinStdlibLibrary()
    val result =
      validate(
        """
        @AssistedInject
        class Widget(@Assisted val id: String) {
          @AssistedFactory
          interface Factory {
            fun create(id: String): Widget
          }
        }

        @Inject
        class Consumer(
          val first: Lazy<Widget.Factory>,
          val second: Lazy<Widget.Factory>,
        )

        @DependencyGraph
        interface AppGraph {
          val consumer: Consumer
        }
        """,
      )

    val diagnostics = result.diagnostics.filter { it.id == MetroDiagnosticId.INVALID_BINDING }
    assertEquals(2, diagnostics.size)
    assertEquals(
      setOf("first", "second"),
      diagnostics.mapTo(mutableSetOf()) {
        (it.stack.first().pointer?.element as? KtParameter)?.name
      },
    )
  }

  fun testLazyFactorySourceLookupVisitsEachParameterOnce() {
    module.addKotlinStdlibLibrary()
    val consumerCount = 32
    val source = buildString {
      appendLine(
        """
        @AssistedInject
        class Widget(@Assisted val id: String) {
          @AssistedFactory
          interface Factory {
            fun create(id: String): Widget
          }
        }
        """
          .trimIndent(),
      )
      repeat(consumerCount) { number ->
        appendLine("@Inject class Consumer$number(val factory: Lazy<Widget.Factory>)")
      }
      appendLine("@DependencyGraph interface AppGraph {")
      repeat(consumerCount) { number ->
        appendLine("  val consumer$number: Consumer$number")
      }
      appendLine("}")
    }
    val file = myFixture.configureMetroFile(source)
    val index = project.service<MetroResolutionService>().awaitIndex(file)
    val graph = index.graphs.single { it.name == "AppGraph" }
    val queryContext = checkNotNull(index.queryContext(index.contextsFor(graph).single()))
    var parameterScopeChecks = 0
    val countedContext =
      GraphQueryContext(
        queryContext.graphContext,
        queryContext.graphModule,
        DeclarationResolutionScope { element ->
          if (element is KtParameter && element.name == "factory") parameterScopeChecks++
          queryContext.resolutionScope.contains(element)
        },
        queryContext.containers,
      )

    val result = index.withResolutionSession { session ->
      KaBindingGraph(
          session,
          countedContext,
          file.metroIdeState().options,
          ValidationSourceSnapshot.capture(index, countedContext),
        )
        .seal()
    }
    val diagnostics = result.diagnostics.filter { it.id == MetroDiagnosticId.INVALID_BINDING }
    val parameters = diagnostics.map { it.stack.first().pointer?.element as? KtParameter }

    assertEquals(consumerCount, diagnostics.size)
    assertTrue(parameters.all { it?.name == "factory" })
    assertEquals(consumerCount, parameters.distinct().size)
    assertTrue(
      "Expected linear source lookup, got $parameterScopeChecks parameter scope checks",
      parameterScopeChecks <= consumerCount * 2,
    )
  }

  fun testLazyAssistedFactoryProviderDependencyIsRejected() {
    module.addKotlinStdlibLibrary()
    val result =
      validate(
        """
        @AssistedInject
        class Widget(@Assisted val id: String) {
          @AssistedFactory
          interface Factory {
            fun create(id: String): Widget
          }
        }

        @DependencyGraph
        interface AppGraph {
          val text: String

          @Provides fun provideText(factory: Lazy<Widget.Factory>): String = "ready"
        }
        """,
      )

    assertEquals(listOf(MetroDiagnosticId.INVALID_BINDING), result.diagnostics.map { it.id })
  }

  fun testEachSameKeyLazyFactoryProviderParameterKeepsItsSource() {
    module.addKotlinStdlibLibrary()
    val result =
      validate(
        """
        @AssistedInject
        class Widget(@Assisted val id: String) {
          @AssistedFactory
          interface Factory {
            fun create(id: String): Widget
          }
        }

        @DependencyGraph
        interface AppGraph {
          val text: String

          @Provides
          fun provideText(first: Lazy<Widget.Factory>, second: Lazy<Widget.Factory>): String = "ready"
        }
        """,
      )

    val diagnostics = result.diagnostics.filter { it.id == MetroDiagnosticId.INVALID_BINDING }
    assertEquals(2, diagnostics.size)
    assertEquals(
      setOf("first", "second"),
      diagnostics.mapTo(mutableSetOf()) {
        (it.stack.first().pointer?.element as? KtParameter)?.name
      },
    )
  }

  fun testLazyAssistedFactoryInjectedMemberIsRejected() {
    module.addKotlinStdlibLibrary()
    val result =
      validate(
        """
        @AssistedInject
        class Widget(@Assisted val id: String) {
          @AssistedFactory
          interface Factory {
            fun create(id: String): Widget
          }
        }

        @Inject
        class Consumer {
          @Inject lateinit var factory: Lazy<Widget.Factory>
        }

        @DependencyGraph
        interface AppGraph {
          val consumer: Consumer
        }
        """,
      )

    assertEquals(listOf(MetroDiagnosticId.INVALID_BINDING), result.diagnostics.map { it.id })
  }

  fun testLazyAssistedMemberRequestedThroughAnInjectorIsReportedOnce() {
    module.addKotlinStdlibLibrary()
    val result =
      validate(
        """
        @AssistedInject
        class Widget(@Assisted val id: String) {
          @AssistedFactory
          interface Factory {
            fun create(id: String): Widget
          }
        }

        @Inject
        class Consumer {
          @Inject lateinit var factory: Lazy<Widget.Factory>
        }

        @DependencyGraph
        interface AppGraph {
          val consumer: Consumer

          fun inject(consumer: Consumer)
        }
        """,
      )

    assertEquals(listOf(MetroDiagnosticId.INVALID_BINDING), result.diagnostics.map { it.id })
  }

  fun testInjectorOnlyLazyAssistedMemberIsReportedOnce() {
    module.addKotlinStdlibLibrary()
    val result =
      validate(
        """
        @AssistedInject
        class Widget(@Assisted val id: String) {
          @AssistedFactory
          interface Factory {
            fun create(id: String): Widget
          }
        }

        class Target {
          @Inject lateinit var factory: Lazy<Widget.Factory>
        }

        @DependencyGraph
        interface AppGraph {
          fun inject(target: Target)
        }
        """,
      )

    assertEquals(listOf(MetroDiagnosticId.INVALID_BINDING), result.diagnostics.map { it.id })
    assertEquals(
      "factory",
      (result.diagnostics.single().stack.first().pointer?.element as? KtProperty)?.name,
    )
  }

  fun testEachLazyFactoryInjectedMethodParameterKeepsItsSource() {
    module.addKotlinStdlibLibrary()
    val result =
      validate(
        """
        @AssistedInject
        class Widget(@Assisted val id: String) {
          @AssistedFactory
          interface Factory {
            fun create(id: String): Widget
          }
        }

        class Target {
          @Inject
          fun install(first: Lazy<Widget.Factory>, second: Lazy<Widget.Factory>) = Unit
        }

        @DependencyGraph
        interface AppGraph {
          fun inject(target: Target)
        }
        """,
      )

    val diagnostics = result.diagnostics.filter { it.id == MetroDiagnosticId.INVALID_BINDING }
    assertEquals(2, diagnostics.size)
    assertEquals(
      setOf("first", "second"),
      diagnostics.mapTo(mutableSetOf()) {
        (it.stack.first().pointer?.element as? KtParameter)?.name
      },
    )
  }

  fun testInheritedGenericInjectedMethodLazyFactoryParametersKeepTheirSources() {
    module.addKotlinStdlibLibrary()
    val result =
      validate(
        """
        @AssistedInject
        class Widget(@Assisted val id: String) {
          @AssistedFactory
          interface Factory {
            fun create(id: String): Widget
          }
        }

        @HasMemberInjections
        open class MemberBase<T> {
          @Inject
          fun install(first: Lazy<Widget.Factory>, second: Lazy<Widget.Factory>) = Unit
        }

        class Target : MemberBase<String>()

        @DependencyGraph
        interface AppGraph {
          fun inject(target: Target)
        }
        """,
      )

    val diagnostics = result.diagnostics.filter { it.id == MetroDiagnosticId.INVALID_BINDING }
    assertEquals(2, diagnostics.size)
    assertEquals(
      setOf("first", "second"),
      diagnostics.mapTo(mutableSetOf()) {
        (it.stack.first().pointer?.element as? KtParameter)?.name
      },
    )
  }

  fun testLazyAssistedFactoryInsideItsOwnTargetIsRejected() {
    module.addKotlinStdlibLibrary()
    val result =
      validate(
        """
        @AssistedInject
        class Widget<T>(@Assisted val id: String, val factory: Lazy<Factory<T>>) {
          @AssistedFactory
          interface Factory<T> {
            fun create(id: String): Widget<T>
          }
        }

        @DependencyGraph
        interface AppGraph {
          val factory: Widget.Factory<Int>
        }
        """,
      )

    assertEquals(listOf(MetroDiagnosticId.INVALID_BINDING), result.diagnostics.map { it.id })
    assertTrue(
      result.diagnostics.single().render(),
      "Lazy<Factory>" in result.diagnostics.single().render(),
    )
  }

  fun testQualifiedLazyAssistedFactoryIsRejectedBeforeMissingBinding() {
    module.addKotlinStdlibLibrary()
    val result =
      validate(
        """
        @Qualifier annotation class Chosen

        @AssistedInject
        class Widget(@Assisted val id: String) {
          @AssistedFactory
          interface Factory {
            fun create(id: String): Widget
          }
        }

        @DependencyGraph
        interface AppGraph {
          @Chosen val factory: Lazy<Widget.Factory>
        }
        """,
      )

    assertEquals(MetroDiagnosticId.INVALID_BINDING, result.diagnostics.first().id)
    assertTrue(
      result.diagnostics.first().render(),
      "Lazy<Factory>" in result.diagnostics.first().render(),
    )
  }

  fun testExplicitQualifiedFactoryProviderDoesNotMakeLazyInjectionValid() {
    module.addKotlinStdlibLibrary()
    val result =
      validate(
        """
        @Qualifier annotation class Chosen

        @AssistedInject
        class Widget(@Assisted val id: String) {
          @AssistedFactory
          interface Factory {
            fun create(id: String): Widget
          }
        }

        @DependencyGraph
        interface AppGraph {
          @Chosen val factory: Lazy<Widget.Factory>

          @Provides @Chosen fun provideFactory(): Widget.Factory = error("unused")
        }
        """,
      )

    assertEquals(listOf(MetroDiagnosticId.INVALID_BINDING), result.diagnostics.map { it.id })
  }

  fun testExcludedAssistedFactoryStillRejectsQualifiedLazyInjection() {
    module.addKotlinStdlibLibrary()
    val result =
      validate(
        """
        @Qualifier annotation class Chosen

        interface PublicFactory {
          fun create(id: String): Widget
        }

        @AssistedInject
        class Widget(@Assisted val id: String)

        @AssistedFactory @ContributesBinding(AppScope::class)
        interface WidgetFactory : PublicFactory {
          override fun create(id: String): Widget
        }

        @DependencyGraph(AppScope::class, excludes = [WidgetFactory::class])
        interface AppGraph {
          @Chosen val factory: Lazy<WidgetFactory>

          @Provides @Chosen
          fun provideFactory(): WidgetFactory = error("unused")
        }
        """,
      )

    assertEquals(listOf(MetroDiagnosticId.INVALID_BINDING), result.diagnostics.map { it.id })
    val diagnostic = result.diagnostics.single().render()
    assertTrue(diagnostic, "Lazy<WidgetFactory>" in diagnostic)
    assertTrue(diagnostic, "@AssistedFactory-annotated type" in diagnostic)
  }

  fun testBinaryLazyAssistedFactoryIsRejected() {
    module.addKotlinStdlibLibrary()
    module.withMetroLibFixtureLibrary {
      val result =
        validate(
          """
          import libtest.LibGenericAssistedExample

          @DependencyGraph
          interface AppGraph {
            val factory: Lazy<LibGenericAssistedExample.Factory<Int>>

            @Provides fun provideInt(): Int = 1
          }
          """,
        )

      assertEquals(listOf(MetroDiagnosticId.INVALID_BINDING), result.diagnostics.map { it.id })
    }
  }

  fun testQualifiedBinaryLazyAssistedFactoryIsRejected() {
    module.addKotlinStdlibLibrary()
    module.withMetroLibFixtureLibrary {
      val result =
        validate(
          """
          import libtest.LibEndpoint
          import libtest.LibGenericAssistedExample

          @DependencyGraph
          interface AppGraph {
            @LibEndpoint("selected")
            val factory: Lazy<LibGenericAssistedExample.Factory<Int>>

            @Provides fun provideInt(): Int = 1
          }
          """,
        )

      assertEquals(MetroDiagnosticId.INVALID_BINDING, result.diagnostics.first().id)
    }
  }

  fun testProviderOfLazyAssistedFactoryDoesNotUseTheDirectLazyDiagnostic() {
    module.addKotlinStdlibLibrary()
    val result =
      validate(
        """
        @AssistedInject
        class Widget(@Assisted val id: String) {
          @AssistedFactory
          interface Factory {
            fun create(id: String): Widget
          }
        }

        @Inject class Consumer(val factory: Provider<Lazy<Widget.Factory>>)

        @DependencyGraph
        interface AppGraph {
          val consumer: Consumer
        }
        """,
      )

    assertTrue(result.diagnostics.joinToString { it.render() }, result.diagnostics.isEmpty())
  }

  fun testAssistedClassIsOnlyAvailableForGraphValidation() {
    val file =
      myFixture.configureMetroFile(
        """
        @AssistedInject class Widget(@Assisted val id: String)

        @AssistedFactory
        interface WidgetFactory {
          fun create(id: String): Widget
        }

        @Inject class Screen(val widget: Widget)

        @DependencyGraph
        interface AppGraph {
          val screen: Screen
        }
        """,
      )
    val index = project.service<MetroResolutionService>().awaitIndex(file)
    val declarations = file.declarationsIncludingNested()
    val widget = declarations.klass("Widget")
    val consumer = checkNotNull(index.consumerEntryAt(declarations.parameter("widget")))

    assertTrue(index.bindingEntriesAt(widget).isEmpty())
    assertTrue(index.bindingsFor(consumer).isEmpty())

    val graph = index.graphs.single()
    val result =
      project
        .service<MetroGraphValidationService>()
        .validate(file, index.contextsFor(graph).single())
        .requireCompleted()
    assertEquals(listOf(MetroDiagnosticId.INVALID_BINDING), result.diagnostics.map { it.id })
  }

  fun testAssistedClassRequestWithProviderIsRejectedWithoutDuplicate() {
    // The compiler rejects unqualified requests of assisted types even with an explicit
    // provider, as its AssistedTypesCannotBeProvidedWithoutQualifiers fixture shows.
    val result =
      validate(
        """

        @AssistedInject class Widget(@Assisted val id: String)

        @AssistedFactory
        interface WidgetFactory {
          fun create(id: String): Widget
        }

        @DependencyGraph
        interface AppGraph {
          val widget: Widget

          @Provides
          fun provideWidget(factory: WidgetFactory): Widget = factory.create("default")
        }
        """,
      )
    val diagnostic = result.diagnostics.single()
    assertEquals(MetroDiagnosticId.INVALID_BINDING, diagnostic.id)
    assertTrue(diagnostic.render(), "uses assisted injection" in diagnostic.render())
  }

  fun testExplicitProviderOfInjectClassWinsWithoutDuplicate() {
    // An explicit binding silently shadows the class's own inject constructor, matching the
    // compiler's cache-first lookup.
    val result =
      validate(
        """

        @Inject class Thing

        @DependencyGraph
        interface AppGraph {
          val thing: Thing

          @Provides
          fun provideThing(): Thing = Thing()
        }
        """,
      )
    assertTrue(result.diagnostics.toString(), result.diagnostics.isEmpty())
  }

  fun testGraphExtensionSealsAgainstParentChain() {
    val result =
      validate(
        """

        interface Api

        interface ApiProviders {
          @Provides fun provideApi(): Api = object : Api {}
        }

        @Inject class ChildThing(val api: Api)

        @GraphExtension
        interface ChildGraph {
          val childThing: ChildThing
        }

        @DependencyGraph(bindingContainers = [ApiProviders::class])
        interface AppGraph {
          val child: ChildGraph
        }
        """,
        graphName = "ChildGraph",
      )
    assertTrue(result.diagnostics.joinToString { it.render() }, result.diagnostics.isEmpty())
    assertTrue(result.topology!!.sortedKeys.any { it.renderedType == "test.ChildThing" })
  }

  /** Validates every context of [graphName], keyed by its parent chain's graph names. */
  private fun validateEachContext(
    source: String,
    graphName: String,
  ): Map<List<String?>, KaGraphValidationResult.Completed> {
    val file = myFixture.configureMetroFile(source)
    val index = project.service<MetroResolutionService>().awaitIndex(file)
    val graph = index.graphs.single { it.name == graphName }
    val service = project.service<MetroGraphValidationService>()
    return index.contextsFor(graph).associate { context ->
      context.chain.map { it.name } to service.validate(file, context).requireCompleted()
    }
  }

  private fun assertNoDiagnostics(results: Map<List<String?>, KaGraphValidationResult.Completed>) {
    assertTrue("Expected at least one graph context", results.isNotEmpty())

    for ([chain, result] in results) {
      assertTrue(
        "$chain: ${result.diagnostics.joinToString { it.render() }}",
        result.diagnostics.isEmpty(),
      )
    }
  }

  fun testImplicitExtensionFactoryProvidesInputIsBoundInChild() {
    val source =
      """
      @GraphExtension
      interface ChildGraph {
        val input: String
        val count: Int
      }

      @DependencyGraph
      interface AppGraph {
        @Provides fun provideCount(): Int = 3

        fun createChild(@Provides input: String): ChildGraph
      }
      """
    val parent = validate(source)
    assertTrue(parent.diagnostics.joinToString { it.render() }, parent.diagnostics.isEmpty())
    // The parent has no binding for the extension type or for the child's inputs.
    val parentKeys = parent.topology!!.sortedKeys.map { it.renderedType }
    assertFalse(parentKeys.toString(), "test.ChildGraph" in parentKeys)
    assertFalse(parentKeys.toString(), "kotlin.String" in parentKeys)

    val children = validateEachContext(source, "ChildGraph")
    assertEquals(listOf(listOf("ChildGraph", "AppGraph")), children.keys.toList())
    assertNoDiagnostics(children)
    val childKeys = children.values.single().topology!!.sortedKeys.map { it.renderedType }
    assertTrue(childKeys.toString(), "kotlin.String" in childKeys)
  }

  fun testImplicitExtensionFactoryInputsStayWithTheirParent() {
    val children =
      validateEachContext(
        """
        @GraphExtension
        interface ChildGraph {
          val label: String
        }

        @DependencyGraph
        interface FirstParent {
          fun createChild(@Provides label: String): ChildGraph
        }

        @DependencyGraph
        interface SecondParent {
          @Provides fun provideLabel(prefix: Char, id: Int): String = "${'$'}prefix${'$'}id"

          fun createChild(@Provides prefix: Char, @Provides id: Int): ChildGraph
        }

        interface Creator<T> {
          fun createChild(@Provides input: T): ChildGraph
        }

        @DependencyGraph interface ThirdParent : Creator<String>
        @DependencyGraph interface FourthParent : Creator<Long>

        interface Unrelated {
          fun create(@Provides label: String): ChildGraph
        }
        """,
        "ChildGraph",
      )

    assertEquals(
      setOf("FirstParent", "SecondParent", "ThirdParent", "FourthParent"),
      children.keys.mapTo(mutableSetOf()) { it.last() },
    )
    // Another parent's input never reaches this parent's child.
    val missing = listOf("ChildGraph", "FourthParent")
    val diagnostic = children.getValue(missing).diagnostics.single()
    assertEquals(MetroDiagnosticId.MISSING_BINDING, diagnostic.id)
    assertTrue(diagnostic.render(), "No binding found for String" in diagnostic.render())
    assertNoDiagnostics(children - listOf(missing))
  }

  fun testImplicitExtensionFactoryIncludesInputs() {
    val source =
      """
      @BindingContainer
      class ChildBindings(private val prefix: String) {
        @Provides fun provideMessage(count: Int): String = "${'$'}prefix${'$'}count"
      }

      class Settings(val enabled: Boolean)

      @GraphExtension
      interface ChildGraph {
        val message: String
        val enabled: Boolean
      }

      @DependencyGraph
      interface AppGraph {
        @Provides fun provideCount(): Int = 3

        fun createChild(@Includes bindings: ChildBindings, @Includes settings: Settings): ChildGraph
      }
      """
    val parent = validate(source)
    assertTrue(parent.diagnostics.joinToString { it.render() }, parent.diagnostics.isEmpty())
    assertNoDiagnostics(validateEachContext(source, "ChildGraph"))
  }

  fun testInheritedAndContributedImplicitExtensionFactories() {
    val source =
      """
      @GraphExtension
      interface ChildGraph {
        val input: String
      }

      @GraphExtension
      interface OtherChildGraph {
        val id: Long
      }

      interface ChildFactories {
        fun createChild(@Provides input: String): ChildGraph
      }

      @ContributesTo(AppScope::class)
      interface OtherChildFactories {
        fun createOtherChild(@Provides id: Long): OtherChildGraph
      }

      @DependencyGraph(AppScope::class)
      interface AppGraph : ChildFactories
      """
    val parent = validate(source)
    assertTrue(parent.diagnostics.joinToString { it.render() }, parent.diagnostics.isEmpty())
    assertNoDiagnostics(validateEachContext(source, "ChildGraph"))
    assertNoDiagnostics(validateEachContext(source, "OtherChildGraph"))
  }

  fun testInheritedFactorySamProvidesInputStaysAFactoryInput() {
    // BaseFactory looks like an implicit creator from its shape, but its function is a factory SAM.
    val source =
      """
      interface BaseFactory {
        fun create(@Provides input: String): ChildGraph
      }

      @GraphExtension
      interface ChildGraph {
        val input: String

        @GraphExtension.Factory
        interface Factory : BaseFactory
      }

      @DependencyGraph
      interface AppGraph {
        val childFactory: ChildGraph.Factory
      }

      @DependencyGraph
      interface OtherGraph : ChildGraph.Factory
      """
    assertNoDiagnostics(validateEachContext(source, "ChildGraph"))
  }

  fun testSeparateGraphExtensionFactoryIsInjectableInProvider() {
    val result =
      validateWithoutLibraryResolution(
        """
        interface ChildScope

        class Consumer(val factory: ChildGraph.Factory)

        @GraphExtension(ChildScope::class)
        interface ChildGraph {
          @GraphExtension.Factory
          interface Factory {
            fun create(): ChildGraph
          }
        }

        interface FactoryAccessors {
          val childFactory: ChildGraph.Factory
        }

        @DependencyGraph
        interface AppGraph : FactoryAccessors {
          val consumer: Consumer

          @Provides
          fun provideConsumer(factory: ChildGraph.Factory): Consumer = Consumer(factory)
        }
        """,
      )

    assertTrue(result.diagnostics.joinToString { it.render() }, result.diagnostics.isEmpty())
    val consumer =
      result.bindings.asMap().values.single { it.typeKey.renderedType == "test.Consumer" }
    assertTrue(consumer is KaBinding.Provided)
    assertTrue(consumer.dependencies.any { it.typeKey.renderedType == "test.ChildGraph.Factory" })

    val factory =
      result.bindings.asMap().values.single {
        it.typeKey.renderedType == "test.ChildGraph.Factory"
      }
    assertTrue(factory is KaBinding.GraphExtension && factory.isFactory)
    assertNull(factory.scope)
    assertEquals(listOf("test.AppGraph"), factory.dependencies.map { it.typeKey.renderedType })
  }

  fun testContributedGraphExtensionFactoryAliasKeepsParentOwnershipAndExplicitPrecedence() {
    val file =
      myFixture.configureMetroFile(
        """
        interface ChildScope

        @GraphExtension(ChildScope::class)
        interface ChildGraph : ManualBindings {
          val int: Int

          @ContributesTo(AppScope::class)
          @GraphExtension.Factory
          interface Factory {
            fun createChild(): ChildGraph
          }
        }

        interface ManualBindings : FactoryProvider

        @ContributesTo(AppScope::class)
        interface FactoryProvider {
          val childFactory: ChildGraph.Factory
        }

        @DependencyGraph(AppScope::class)
        interface AppGraph {
          @Provides fun provideInt(): Int = 3
        }

        @DependencyGraph(AppScope::class)
        interface OverrideGraph {
          @Provides fun provideInt(): Int = 4

          @Provides
          fun explicitFactory(): ChildGraph.Factory = error("unused")
        }
        """,
      )
    val index = project.service<MetroResolutionService>().awaitIndex(file)
    val parent = index.graphs.single { it.name == "AppGraph" }
    val parentContext = index.contextsFor(parent).single()
    val child = index.graphs.single { it.name == "ChildGraph" }
    val childContext = index.contextsFor(child).single { it.chain.drop(1) == parentContext.chain }
    val validationService = project.service<MetroGraphValidationService>()
    val parentResult = validationService.validate(file, parentContext).requireCompleted()
    val childResult = validationService.validate(file, childContext).requireCompleted()

    for (result in listOf(parentResult, childResult)) {
      assertTrue(result.diagnostics.joinToString { it.render() }, result.diagnostics.isEmpty())
      val factory =
        result.bindings.asMap().values.single {
          it.typeKey.renderedType == "test.ChildGraph.Factory"
        }
      assertTrue(factory is KaBinding.Alias)
      assertEquals(listOf("test.AppGraph"), factory.dependencies.map { it.typeKey.renderedType })
      assertTrue(
        result.bindings.any { key, binding ->
          key.renderedType == "test.AppGraph" && binding is KaBinding.GraphInstance
        },
      )
    }

    val overrideGraph = index.graphs.single { it.name == "OverrideGraph" }
    val overrideResult =
      validationService.validate(file, index.contextsFor(overrideGraph).single()).requireCompleted()
    assertTrue(
      overrideResult.diagnostics.joinToString { it.render() },
      overrideResult.diagnostics.isEmpty(),
    )
    val explicitFactory =
      overrideResult.bindings.asMap().values.single {
        it.typeKey.renderedType == "test.ChildGraph.Factory"
      }
    assertTrue(explicitFactory is KaBinding.Provided)
    assertSame(
      file.declarationsIncludingNested().function("explicitFactory"),
      explicitFactory.pointer.element,
    )
  }

  fun testParentAndChildCollectionRootsReuseScopedContributedElements() {
    module.addKotlinStdlibLibrary()
    val file =
      myFixture.configureMetroFile(
        """
        interface Route

        @SingleIn(AppScope::class)
        @ContributesIntoSet(AppScope::class)
        class FirstRoute : Route

        @SingleIn(AppScope::class)
        @ContributesIntoSet(AppScope::class)
        class SecondRoute : Route

        @ContributesTo(AppScope::class)
        interface RouteBindings {
          @Multibinds(allowEmpty = true) fun routes(): Set<Route>
        }

        @GraphExtension
        interface ChildGraph {
          val routes: Set<Route>
        }

        @DependencyGraph(AppScope::class)
        interface AppGraph {
          val child: ChildGraph
        }
        """,
      )
    val index = project.service<MetroResolutionService>().awaitIndex(file)
    val parent = index.graphs.single { it.name == "AppGraph" }
    val results =
      project.service<MetroGraphValidationService>().validateWithExtensions(file, parent)
    val childResult = results.first().requireCompleted()
    val parentResult = results.last().requireCompleted()

    assertEquals(2, results.size)
    assertTrue(
      childResult.diagnostics.joinToString { it.render() },
      childResult.diagnostics.isEmpty(),
    )
    assertTrue(
      parentResult.diagnostics.joinToString { it.render() },
      parentResult.diagnostics.isEmpty(),
    )
    val parentElements =
      parentResult.bindings.asMap().filterKeys {
        it.qualifier?.classId == MetroClassIds.multibindingElement
      }
    assertEquals(2, parentElements.size)
    assertTrue(parentElements.values.all { it is KaBinding.Alias })
    assertEquals(
      setOf("test.FirstRoute", "test.SecondRoute"),
      parentElements.values.map { it.originClassId?.asFqNameString() }.toSet(),
    )
    assertEquals(parentElements.keys, childResult.parentReservations.keys)
    val parentCollection =
      parentResult.bindings.asMap().values.single {
        it.typeKey.renderedType == "kotlin.collections.Set<test.Route>"
      } as KaBinding.Multibinding
    assertEquals(parentElements.keys, parentCollection.sourceBindings.toSet())
    for (key in parentElements.keys) {
      val childElement = childResult.bindings[key] as KaBinding.GraphDependency
      assertTrue(childElement.isParentScoped)
      assertEquals("test.AppGraph", childElement.ownerKey.renderedType)
    }
  }

  /** A child can collect a class whose instance belongs to its parent scope. */
  fun testChildContributedSetElementUsesAncestorScope() {
    assertChildContributionScope()
  }

  /** The map entry stays in the child while its exposed implementation belongs to the parent. */
  fun testChildContributedMapElementUsesAncestorScope() {
    assertChildContributionScope(isMap = true)
  }

  /** A child provider can supply an implementation whose constructor belongs to a parent scope. */
  fun testChildContributedAliasUsesExplicitImplementationProvider() {
    assertChildContributionScope(provideImplementationLocally = true)
  }

  /** A generated set provider must use a scope supported by the graph that aggregates it. */
  fun testChildGeneratedSetElementWithAncestorScopeStaysLocal() {
    assertChildContributionScope(exposeImplementation = false)
  }

  /** A generated map provider must use a scope supported by the graph that aggregates it. */
  fun testChildGeneratedMapElementWithAncestorScopeStaysLocal() {
    assertChildContributionScope(isMap = true, exposeImplementation = false)
  }

  /** Checks the lifetime of class contributions aggregated by a child graph. */
  private fun assertChildContributionScope(
    isMap: Boolean = false,
    exposeImplementation: Boolean = true,
    provideImplementationLocally: Boolean = false,
  ) {
    module.addKotlinStdlibLibrary()
    project.setMetroOptions("generate-contribution-providers" to "true")
    val implementationExposure =
      if (exposeImplementation) {
        "@ExposeImplBinding"
      } else {
        ""
      }
    val contribution =
      if (isMap) {
        "@ContributesIntoMap(ConversationViewModelScope::class) @StringKey(\"decoration\")"
      } else {
        "@ContributesIntoSet(ConversationViewModelScope::class)"
      }
    val collectionType =
      if (isMap) {
        "Map<String, Decoration>"
      } else {
        "Set<Decoration>"
      }
    val localProvider =
      if (provideImplementationLocally) {
        "@Provides fun decoration(): DecorationImpl = DecorationImpl()"
      } else {
        ""
      }
    val file =
      myFixture.configureMetroFile(
        """
        abstract class ConversationScope
        abstract class ConversationViewModelScope
        interface Decoration

        $contribution
        $implementationExposure
        @SingleIn(ConversationScope::class)
        @Inject class DecorationImpl : Decoration

        @GraphExtension(ConversationViewModelScope::class)
        interface ConversationViewModelGraph {
          val decorations: $collectionType

          $localProvider
        }

        @DependencyGraph(ConversationScope::class)
        interface ConversationGraph {
          val viewModel: ConversationViewModelGraph
        }
        """,
      )
    val index = refreshedIndex(file)
    val parent = index.graphs.single { it.name == "ConversationGraph" }
    val results =
      project.service<MetroGraphValidationService>().validateWithExtensions(file, parent).map {
        it.requireCompleted()
      }
    assertEquals(2, results.size)
    val childResult = results.first()
    val parentResult = results.last()
    if (!exposeImplementation) {
      assertEquals(
        listOf(MetroDiagnosticId.INCOMPATIBLY_SCOPED_BINDINGS),
        childResult.diagnostics.map { it.id },
      )
      assertTrue(parentResult.diagnostics.toString(), parentResult.diagnostics.isEmpty())
      return
    }
    for (result in results) {
      assertTrue(result.diagnostics.joinToString { it.render() }, result.diagnostics.isEmpty())
    }
    val collection =
      childResult.bindings.asMap().values.filterIsInstance<KaBinding.Multibinding>().single()
    val elementKey = collection.sourceBindings.single()
    val childElement = childResult.bindings[elementKey] as KaBinding.Alias
    assertTrue(childElement.isClassContribution)
    assertNull(childElement.scope)
    val implementationKey = checkNotNull(childElement.consumedKey).typeKey
    if (provideImplementationLocally) {
      val childImplementation = childResult.bindings[implementationKey] as KaBinding.Provided
      assertNull(childImplementation.scope)
      assertSame(
        file.declarationsIncludingNested().function("decoration"),
        childImplementation.pointer.element,
      )
      assertTrue(childResult.parentReservations.isEmpty())
      assertNull(parentResult.bindings[implementationKey])
      assertNull(parentResult.bindings[elementKey])
      return
    }
    val childImplementation = childResult.bindings[implementationKey] as KaBinding.GraphDependency
    assertTrue(childImplementation.isParentScoped)
    assertEquals("test.ConversationGraph", childImplementation.ownerKey.renderedType)
    assertEquals(setOf(implementationKey), childResult.parentReservations.keys)
    assertNull(parentResult.bindings[elementKey])
    val parentImplementation = checkNotNull(parentResult.bindings[implementationKey])
    val implementation = file.declarationsIncludingNested().klass("DecorationImpl")
    assertSame(implementation, parentImplementation.pointer.element)
    assertTrue(parentImplementation is KaBinding.ConstructorInjected)
    assertTrue(parentImplementation.scope in parentResult.graph.scopingAnnotations)
    if (isMap) {
      val sourceAlias =
        index.bindingEntriesAt(implementation).filterIsInstance<KaBinding.Alias>().single()
      assertNotNull(childElement.mapKeyValue)
      assertEquals(sourceAlias.mapKeyValue, childElement.mapKeyValue)
    }
  }

  /** A provider authored in a child contribution must use a scope supported by the child. */
  fun testChildContributedModuleProviderWithAncestorScopeStaysLocal() {
    project.setMetroOptions("generate-contribution-providers" to "true")
    val result =
      validate(
        """
        abstract class ConversationScope
        abstract class ConversationViewModelScope
        interface Decoration

        @ContributesTo(ConversationViewModelScope::class)
        interface DecorationModule {
          @Provides @IntoSet @SingleIn(ConversationScope::class)
          fun decoration(): Decoration = object : Decoration {}
        }

        @GraphExtension(ConversationViewModelScope::class)
        interface ConversationViewModelGraph {
          val decorations: Set<Decoration>
        }

        @DependencyGraph(ConversationScope::class)
        interface ConversationGraph {
          val viewModel: ConversationViewModelGraph
        }
        """,
        graphName = "ConversationViewModelGraph",
      )

    assertEquals(
      listOf(MetroDiagnosticId.INCOMPATIBLY_SCOPED_BINDINGS),
      result.diagnostics.map { it.id },
    )
  }

  fun testSharedMapCollectionViewsReuseSyntheticElements() {
    module.addKotlinStdlibLibrary()
    val result =
      validate(
        """
        class Value

        @DependencyGraph
        interface AppGraph {
          val values: Map<String, Value>
          val providers: Map<String, Provider<Value>>

          @Provides @IntoMap @StringKey("only") fun value(): Value = Value()
        }
        """,
      )

    assertTrue(result.diagnostics.joinToString { it.render() }, result.diagnostics.isEmpty())
    val elements =
      result.bindings.asMap().filterKeys {
        it.qualifier?.classId == MetroClassIds.multibindingElement
      }
    assertEquals(1, elements.size)
    assertTrue(elements.values.single() is KaBinding.Provided)
    val collections = result.bindings.asMap().values.filterIsInstance<KaBinding.Multibinding>()
    assertEquals(2, collections.size)
    for (collection in collections) {
      assertEquals(elements.keys, collection.sourceBindings.toSet())
    }
  }

  fun testParentScopedSetContributionIsOwnedByParent() {
    assertParentScopedContributionIsOwnedByParent(
      accessor = "val values: Set<String>",
      contribution =
        "@Provides @IntoSet @SingleIn(AppScope::class) fun parentValue(): String = \"parent\"",
      childContribution = "@Provides @IntoSet fun childValue(): String = \"child\"",
    )
  }

  fun testParentScopedMapContributionIsOwnedByParent() {
    assertParentScopedContributionIsOwnedByParent(
      accessor = "val values: Map<String, String>",
      contribution =
        "@Provides @IntoMap @StringKey(\"parent\") @SingleIn(AppScope::class) " +
          "fun parentValue(): String = \"parent\"",
      childContribution =
        "@Provides @IntoMap @StringKey(\"child\") fun childValue(): String = \"child\"",
    )
  }

  fun testParentFactoryIncludedScopedSetContributionIsOwnedByParent() {
    assertParentScopedContributionIsOwnedByParent(
      accessor = "val values: Set<String>",
      contribution =
        "@Provides @IntoSet @SingleIn(AppScope::class) fun parentValue(): String = \"parent\"",
      childContribution = "@Provides @IntoSet fun childValue(): String = \"child\"",
      factoryIncluded = true,
    )
  }

  fun testParentFactoryIncludedScopedMapContributionIsOwnedByParent() {
    assertParentScopedContributionIsOwnedByParent(
      accessor = "val values: Map<String, String>",
      contribution =
        "@Provides @IntoMap @StringKey(\"parent\") @SingleIn(AppScope::class) " +
          "fun parentValue(): String = \"parent\"",
      childContribution =
        "@Provides @IntoMap @StringKey(\"child\") fun childValue(): String = \"child\"",
      factoryIncluded = true,
    )
  }

  private fun assertParentScopedContributionIsOwnedByParent(
    accessor: String,
    contribution: String,
    childContribution: String,
    factoryIncluded: Boolean = false,
  ) {
    val parentContainer =
      if (factoryIncluded) {
        "@BindingContainer class ParentBindings { $contribution }"
      } else {
        ""
      }
    val parentContribution = if (factoryIncluded) "" else contribution
    val parentFactory =
      if (factoryIncluded) {
        """
        @DependencyGraph.Factory
        interface Factory {
          fun create(@Includes bindings: ParentBindings): AppGraph
        }
        """
      } else {
        ""
      }
    val file =
      myFixture.configureMetroFile(
        """
        $parentContainer

        @GraphExtension
        interface ChildGraph {
          $accessor

          $childContribution
        }

        @DependencyGraph(AppScope::class)
        interface AppGraph {
          val child: ChildGraph

          $parentContribution

          $parentFactory
        }
        """,
      )
    val index = project.service<MetroResolutionService>().awaitIndex(file)
    val parent = index.graphs.single { it.name == "AppGraph" }
    val results =
      project.service<MetroGraphValidationService>().validateWithExtensions(file, parent)
    val childResult = results.first().requireCompleted()
    val parentResult = results.last().requireCompleted()

    assertTrue(childResult.diagnostics.toString(), childResult.diagnostics.isEmpty())
    assertTrue(parentResult.diagnostics.toString(), parentResult.diagnostics.isEmpty())
    assertTrue(
      "The child should depend on its parent's scoped collection element",
      childResult.bindings.any { key, binding ->
        key.qualifier?.classId == MetroClassIds.multibindingElement &&
          binding is KaBinding.GraphDependency &&
          binding.isParentScoped
      },
    )
    assertTrue(
      "The parent should retain the real element even without its own collection accessor",
      parentResult.bindings.any { key, binding ->
        key.qualifier?.classId == MetroClassIds.multibindingElement && binding is KaBinding.Provided
      },
    )
    assertTrue(
      "The child's collection should also keep contributions declared by the child",
      childResult.bindings.any { key, binding ->
        key.qualifier?.classId == MetroClassIds.multibindingElement && binding is KaBinding.Provided
      },
    )
  }

  fun testGraphPrivateAccessorInDeclaringGraph() {
    val result =
      validate(
        """
        @DependencyGraph
        interface AppGraph {
          val text: String

          @GraphPrivate @Provides fun provideString(): String = "hello"
        }
        """,
      )

    val diagnostic = result.diagnostics.single()
    assertEquals(MetroDiagnosticId.PRIVATE_BINDING_ERROR, diagnostic.id)
    assertEquals("text", (diagnostic.stack.single().pointer?.element as? KtDeclaration)?.name)
  }

  fun testPrivateMultibindsDeclarationInDeclaringGraph() {
    val result =
      validate(
        """
        @DependencyGraph
        interface AppGraph {
          @GraphPrivate @Multibinds val entries: Set<String>

          @Provides @IntoSet fun entry(): String = "hello"
        }
        """,
      )

    assertTrue(result.diagnostics.isEmpty())
  }

  fun testPrivateBindingReportsEachAccessorForTheSameKey() {
    val result =
      validate(
        """
        @DependencyGraph
        interface AppGraph {
          val first: String
          fun second(): String

          @GraphPrivate @Provides fun secret(): String = "secret"
        }
        """,
      )

    val accessors =
      result.diagnostics.map { diagnostic ->
        assertEquals(MetroDiagnosticId.PRIVATE_BINDING_ERROR, diagnostic.id)
        (diagnostic.stack.single().pointer?.element as? KtDeclaration)?.name
      }
    assertEquals(setOf("first", "second"), accessors.toSet())
  }

  fun testPrivateMultibindsCannotBeExposedByAnotherAccessor() {
    val result =
      validate(
        """
        @DependencyGraph
        interface AppGraph {
          @GraphPrivate @Multibinds(allowEmpty = true) val entries: Set<String>
          val exposed: Set<String>
        }
        """,
      )

    val diagnostic = result.diagnostics.single()
    assertEquals(MetroDiagnosticId.PRIVATE_BINDING_ERROR, diagnostic.id)
    assertEquals("exposed", (diagnostic.stack.single().pointer?.element as? KtDeclaration)?.name)
  }

  fun testGraphPrivateFactoryInputCannotBeExposed() {
    val result =
      validate(
        """
        @DependencyGraph
        interface AppGraph {
          val text: String

          @DependencyGraph.Factory
          interface Factory {
            fun create(@GraphPrivate @Provides text: String): AppGraph
          }
        }
        """,
      )

    assertEquals(listOf(MetroDiagnosticId.PRIVATE_BINDING_ERROR), result.diagnostics.map { it.id })
  }

  fun testPrivateQualifiedBindingDoesNotHideAnUnqualifiedBindingOrPublicAlias() {
    val result =
      validate(
        """
        @DependencyGraph
        interface AppGraph {
          val text: String
          val alias: CharSequence

          @GraphPrivate @Provides @Named("private") fun secret(): String = "private"
          @Provides fun publicText(): String = "public"
          @Binds fun alias(@Named("private") secret: String): CharSequence
        }
        """,
      )

    assertTrue(result.diagnostics.toString(), result.diagnostics.isEmpty())
  }

  fun testGraphPrivateParentBindingIsNotVisibleToChild() {
    val result =
      validate(
        """
        @Inject class ParentValue(val secret: String)

        @GraphExtension
        interface ChildGraph {
          val secret: String
        }

        @DependencyGraph(AppScope::class)
        interface AppGraph {
          val parentValue: ParentValue
          val child: ChildGraph

          @GraphPrivate @Provides @SingleIn(AppScope::class)
          fun secret(): String = "parent"
        }
        """,
        graphName = "ChildGraph",
      )

    assertEquals(listOf(MetroDiagnosticId.MISSING_BINDING), result.diagnostics.map { it.id })
  }

  fun testGraphPrivateParentOptionalBindingIsNotVisibleToChild() {
    project.setMetroOptions("enable-dagger-runtime-interop" to "true")
    myFixture.addFileToProject(
      "dagger/BindsOptionalOf.kt",
      "package dagger\n\nannotation class BindsOptionalOf",
    )
    myFixture.addFileToProject("java/util/Optional.kt", "package java.util\n\nclass Optional<T>")

    val result =
      validate(
        """
        import dagger.BindsOptionalOf
        import java.util.Optional

        interface Service

        @BindingContainer
        interface ParentBindings {
          @GraphPrivate @BindsOptionalOf fun optionalService(): Service
        }

        @GraphExtension
        interface ChildGraph {
          val service: Optional<Service>
        }

        @DependencyGraph(bindingContainers = [ParentBindings::class])
        interface AppGraph {
          val child: ChildGraph
        }
        """,
        graphName = "ChildGraph",
      )

    assertEquals(listOf(MetroDiagnosticId.MISSING_BINDING), result.diagnostics.map { it.id })
  }

  fun testPublicOptionalBindingSurvivesEarlierPrivateDeclaration() {
    assertPublicOptionalBindingSurvivesPrivateDeclaration(privateFirst = true)
  }

  fun testPublicOptionalBindingSurvivesLaterPrivateDeclaration() {
    assertPublicOptionalBindingSurvivesPrivateDeclaration(privateFirst = false)
  }

  private fun assertPublicOptionalBindingSurvivesPrivateDeclaration(privateFirst: Boolean) {
    project.setMetroOptions("enable-dagger-runtime-interop" to "true")
    myFixture.addFileToProject(
      "dagger/BindsOptionalOf.kt",
      "package dagger\n\nannotation class BindsOptionalOf",
    )
    myFixture.addFileToProject("java/util/Optional.kt", "package java.util\n\nclass Optional<T>")
    val privateDeclaration = "@GraphPrivate @BindsOptionalOf fun privateService(): Service"
    val publicDeclaration = "@BindsOptionalOf fun publicService(): Service"
    val declarations =
      if (privateFirst) {
        "$privateDeclaration\n$publicDeclaration"
      } else {
        "$publicDeclaration\n$privateDeclaration"
      }

    val result =
      validate(
        """
        import dagger.BindsOptionalOf
        import java.util.Optional

        interface Service

        @BindingContainer
        interface ParentBindings {
          $declarations
        }

        @GraphExtension
        interface ChildGraph {
          val service: Optional<Service>
        }

        @DependencyGraph(bindingContainers = [ParentBindings::class])
        interface AppGraph {
          val child: ChildGraph
        }
        """,
        graphName = "ChildGraph",
      )

    assertTrue(result.diagnostics.joinToString { it.render() }, result.diagnostics.isEmpty())
  }

  fun testGraphPrivateGetterIsNotVisibleToChild() {
    val result =
      validate(
        """
        @GraphExtension
        interface ChildGraph {
          val secret: String
        }

        @DependencyGraph
        interface AppGraph {
          val child: ChildGraph

          @get:GraphPrivate @get:Provides
          val secret: String
            get() = "parent"
        }
        """,
        graphName = "ChildGraph",
      )

    assertEquals(listOf(MetroDiagnosticId.MISSING_BINDING), result.diagnostics.map { it.id })
  }

  fun testPrivateParentBindingDoesNotHidePublicGrandparentBinding() {
    val result =
      validate(
        """
        @GraphExtension
        interface GrandchildGraph {
          val value: String
        }

        @GraphExtension
        interface ChildGraph {
          val grandchild: GrandchildGraph

          @GraphPrivate @Provides fun childValue(): String = "private child"
        }

        @DependencyGraph
        interface AppGraph {
          val child: ChildGraph

          @Provides fun parentValue(): String = "public parent"
        }
        """,
        graphName = "GrandchildGraph",
      )

    assertTrue(result.diagnostics.toString(), result.diagnostics.isEmpty())
    assertTrue(
      result.bindings.any { key, binding ->
        key.renderedType == "kotlin.String" && !binding.isGraphPrivate
      },
    )
  }

  fun testGraphPrivateSetContributionsStayInTheirOwnerGraph() {
    assertGraphPrivateContributionsStayInOwnerGraph(
      collectionType = "Set<String>",
      privateContribution =
        "@GraphPrivate @Provides @IntoSet fun privateValue(): String = \"private\"",
      publicContribution = "@Provides @IntoSet fun publicValue(): String = \"public\"",
    )
  }

  fun testGraphPrivateMapContributionsStayInTheirOwnerGraph() {
    assertGraphPrivateContributionsStayInOwnerGraph(
      collectionType = "Map<String, String>",
      privateContribution =
        "@GraphPrivate @Provides @IntoMap @StringKey(\"private\") " +
          "fun privateValue(): String = \"private\"",
      publicContribution =
        "@Provides @IntoMap @StringKey(\"public\") " + "fun publicValue(): String = \"public\"",
    )
  }

  private fun assertGraphPrivateContributionsStayInOwnerGraph(
    collectionType: String,
    privateContribution: String,
    publicContribution: String,
  ) {
    val file =
      myFixture.configureMetroFile(
        """
        @GraphExtension
        interface ChildGraph {
          val childValues: $collectionType
        }

        @DependencyGraph(AppScope::class)
        interface AppGraph {
          @GraphPrivate @Multibinds val parentValues: $collectionType
          val child: ChildGraph

          $privateContribution
          $publicContribution
        }
        """,
      )
    val index = project.service<MetroResolutionService>().awaitIndex(file)
    val parent = index.graphs.single { it.name == "AppGraph" }
    val results =
      project.service<MetroGraphValidationService>().validateWithExtensions(file, parent)
    val childResult = results.first().requireCompleted()
    val parentResult = results.last().requireCompleted()

    assertTrue(childResult.diagnostics.toString(), childResult.diagnostics.isEmpty())
    assertTrue(parentResult.diagnostics.toString(), parentResult.diagnostics.isEmpty())
    assertFalse(childResult.bindings.any { _, binding -> binding.isGraphPrivate })
    assertTrue(
      "The parent's private collection declaration should remain private",
      parentResult.bindings.any { _, binding ->
        binding is KaBinding.Multibinding && binding.isGraphPrivate
      },
    )
    assertTrue(
      "The parent's private collection element should remain available to its owner",
      parentResult.bindings.any { _, binding ->
        binding is KaBinding.Provided && binding.isGraphPrivate
      },
    )
    assertTrue(
      "The public parent element should still reach the child's collection",
      childResult.bindings.any { _, binding ->
        binding is KaBinding.Provided && !binding.isGraphPrivate
      },
    )
  }

  fun testPublicParentAliasCanExposePrivateImplementation() {
    val result =
      validate(
        """
        @GraphExtension
        interface ChildGraph {
          val text: CharSequence
        }

        @DependencyGraph(AppScope::class)
        interface AppGraph {
          val child: ChildGraph

          @GraphPrivate @Provides @SingleIn(AppScope::class)
          fun secret(): String = "parent"

          @Binds fun text(value: String): CharSequence
        }
        """,
        graphName = "ChildGraph",
      )

    assertTrue(result.diagnostics.toString(), result.diagnostics.isEmpty())
    assertTrue(
      result.bindings.any { key, binding ->
        key.renderedType == "kotlin.CharSequence" && binding is KaBinding.GraphDependency
      },
    )
    assertFalse(result.bindings.any { key, _ -> key.renderedType == "kotlin.String" })
  }

  fun testGraphPrivateParentAliasIsNotVisibleToChild() {
    val result =
      validate(
        """
        @GraphExtension
        interface ChildGraph {
          val text: CharSequence
        }

        @DependencyGraph
        interface AppGraph {
          val child: ChildGraph

          @Provides fun value(): String = "parent"

          @GraphPrivate @Binds fun text(value: String): CharSequence
        }
        """,
        graphName = "ChildGraph",
      )

    assertEquals(listOf(MetroDiagnosticId.MISSING_BINDING), result.diagnostics.map { it.id })
  }

  fun testPublicParentAliasRemainsVisibleToGrandchild() {
    val result =
      validate(
        """
        @GraphExtension
        interface GrandchildGraph {
          val text: CharSequence
        }

        @GraphExtension
        interface ChildGraph {
          val grandchild: GrandchildGraph
        }

        @DependencyGraph(AppScope::class)
        interface AppGraph {
          val child: ChildGraph

          @GraphPrivate @Provides @SingleIn(AppScope::class)
          fun secret(): String = "parent"

          @Binds fun text(value: String): CharSequence
        }
        """,
        graphName = "GrandchildGraph",
      )

    assertTrue(result.diagnostics.toString(), result.diagnostics.isEmpty())
    assertTrue(
      result.bindings.any { key, binding ->
        key.renderedType == "kotlin.CharSequence" && binding is KaBinding.GraphDependency
      },
    )
    assertFalse(result.bindings.any { key, _ -> key.renderedType == "kotlin.String" })
  }

  fun testGraphPrivateFactoryInputIsNotVisibleToChild() {
    val result =
      validate(
        """
        @GraphExtension
        interface ChildGraph {
          val secret: String
        }

        @DependencyGraph
        interface AppGraph {
          val child: ChildGraph

          @DependencyGraph.Factory
          interface Factory {
            fun create(@GraphPrivate @Provides secret: String): AppGraph
          }
        }
        """,
        graphName = "ChildGraph",
      )

    assertEquals(listOf(MetroDiagnosticId.MISSING_BINDING), result.diagnostics.map { it.id })
  }

  fun testMultiParentExtensionSealsEachParentPathIndependently() {
    val file =
      myFixture.configureMetroFile(
        """
        interface LeftOnly
        interface RightOnly

        @Inject class ChildThing(val left: LeftOnly, val right: RightOnly)

        @GraphExtension
        interface ChildGraph {
          val childThing: ChildThing
        }

        @DependencyGraph
        interface LeftParent {
          val child: ChildGraph

          @Provides fun provideLeft(): LeftOnly = object : LeftOnly {}
        }

        @DependencyGraph
        interface RightParent {
          val child: ChildGraph

          @Provides fun provideRight(): RightOnly = object : RightOnly {}
        }
        """,
      )
    val index = project.service<MetroResolutionService>().awaitIndex(file)
    val child = index.graphs.single { it.name == "ChildGraph" }
    val contextsByParent = index.contextsFor(child).associateBy { it.chain[1].name }
    val leftContext = contextsByParent.getValue("LeftParent")
    val rightContext = contextsByParent.getValue("RightParent")
    val validationService = project.service<MetroGraphValidationService>()

    val leftResult = validationService.validate(file, leftContext).requireCompleted()
    assertEquals(listOf(MetroDiagnosticId.MISSING_BINDING), leftResult.diagnostics.map { it.id })
    val leftDiagnostic = leftResult.diagnostics.single().render()
    assertTrue(leftDiagnostic, "RightOnly" in leftDiagnostic)
    assertNotNull(validationService.cachedResult(file, leftContext))
    assertNull(validationService.cachedResult(file, rightContext))

    val rightResult = validationService.validate(file, rightContext).requireCompleted()
    assertEquals(listOf(MetroDiagnosticId.MISSING_BINDING), rightResult.diagnostics.map { it.id })
    val rightDiagnostic = rightResult.diagnostics.single().render()
    assertTrue(rightDiagnostic, "LeftOnly" in rightDiagnostic)

    validationService.clearResults()
    val leftParent = index.graphs.single { it.name == "LeftParent" }
    val progress = mutableListOf<GraphValidationProgress>()
    val traversal = validationService.validateWithExtensions(file, leftParent, progress::add)
    assertEquals(listOf("ChildGraph", "LeftParent"), traversal.map { it.graph.name })
    assertEquals(listOf("ChildGraph", "LeftParent"), progress.map { it.graphName })
    assertEquals(listOf(0, 1), progress.map { it.completed })
    assertEquals(listOf(2, 2), progress.map { it.total })
    assertEquals(
      listOf(
        "Validating Metro graph ChildGraph (1 of 2 graphs)",
        "Validating Metro graph LeftParent (2 of 2 graphs)",
      ),
      progress.map { it.message },
    )
    assertTrue(progress.first().covers(leftContext.path))
    assertFalse(progress.first().covers(rightContext.path))
    assertEquals("LeftParent", traversal.first().context.chain[1].name)
    assertNull(validationService.cachedResult(file, rightContext))
  }

  fun testGraphInstanceIsInjectable() {
    val result =
      validate(
        """

        @Inject class NeedsGraph(val graph: AppGraph)

        @DependencyGraph
        interface AppGraph {
          val needsGraph: NeedsGraph
        }
        """,
      )
    assertTrue(result.diagnostics.joinToString { it.render() }, result.diagnostics.isEmpty())
  }

  fun testGraphLocalProvidersDoNotConflictAcrossGraphs() {
    val source =
      """

      @Inject class SharedConsumer(val url: String)

      @DependencyGraph
      interface AppGraph {
        val consumer: SharedConsumer

        @Provides fun provideUrl(): String = "app"
      }

      @DependencyGraph
      interface OtherGraph {
        val consumer: SharedConsumer

        @Provides fun provideUrl(): String = "other"
      }
      """
    val appResult = validate(source, graphName = "AppGraph")
    assertTrue(appResult.diagnostics.joinToString { it.render() }, appResult.diagnostics.isEmpty())

    val otherResult = validate(source, graphName = "OtherGraph")
    assertTrue(
      otherResult.diagnostics.joinToString { it.render() },
      otherResult.diagnostics.isEmpty(),
    )
  }

  fun testValidatingAParentAlsoValidatesItsExtensions() {
    val file =
      myFixture.configureMetroFile(
        """
        interface MissingThing

        @GraphExtension
        interface ChildGraph {
          val missing: MissingThing
        }

        @DependencyGraph
        interface AppGraph {
          val child: ChildGraph
        }
        """,
      )
    val index = project.service<MetroResolutionService>().awaitIndex(file)
    val appGraph = index.graphs.single { it.name == "AppGraph" }
    val results =
      project.service<MetroGraphValidationService>().validateWithExtensions(file, appGraph)

    // Extensions seal first, the requested graph last
    assertEquals(listOf("ChildGraph", "AppGraph"), results.map { it.graph.name })
    val childResult = results.first().requireCompleted()
    assertEquals(
      listOf(MetroDiagnosticId.MISSING_BINDING),
      childResult.diagnostics.map { it.id },
    )
    assertTrue(results.last().requireCompleted().diagnostics.isEmpty())
  }

  fun testValidatingOneExtensionContextDoesNotValidateItsSiblingContext() {
    val file =
      myFixture.configureMetroFile(
        """
        @GraphExtension
        interface ChildGraph {
          val value: String
        }

        @DependencyGraph
        interface LeftGraph {
          val child: ChildGraph

          @Provides fun value(): String = "left"
        }

        @DependencyGraph
        interface RightGraph {
          val child: ChildGraph
        }
        """,
      )
    val index = project.service<MetroResolutionService>().awaitIndex(file)
    val childGraph = index.graphs.single { it.name == "ChildGraph" }
    val contexts = index.contextsFor(childGraph)
    val leftContext = contexts.single { it.chain[1].name == "LeftGraph" }
    val rightContext = contexts.single { it.chain[1].name == "RightGraph" }
    val validationService = project.service<MetroGraphValidationService>()

    val results = validationService.validateWithExtensions(file, leftContext)

    assertEquals(listOf(leftContext.path), results.map { it.context.path })
    assertTrue(results.single().requireCompleted().diagnostics.isEmpty())
    assertNull(validationService.cachedResult(file, rightContext))
  }

  fun testReplacedContributionKeepsItsOwnInjectableType() {
    val result =
      validate(
        """
        interface Repo

        @Inject @ContributesBinding(AppScope::class)
        class RealRepo : Repo

        @Inject
        @ContributesBinding(AppScope::class, replaces = [RealRepo::class])
        class StubRepo(val real: RealRepo) : Repo

        @DependencyGraph(AppScope::class)
        interface AppGraph {
          val repo: Repo
        }
        """,
      )
    // Replaces drops RealRepo's contributed Repo binding, but RealRepo itself stays injectable
    assertTrue(result.diagnostics.joinToString { it.render() }, result.diagnostics.isEmpty())
    assertTrue(result.topology!!.sortedKeys.any { it.renderedType == "test.RealRepo" })
  }

  fun testReplacementFromInactiveScopeDoesNotRemoveContribution() {
    val result =
      validate(
        """
        object OtherScope
        interface Repo

        @Inject @ContributesBinding(AppScope::class)
        class RealRepo : Repo

        @Inject
        @ContributesBinding(OtherScope::class, replaces = [RealRepo::class])
        class OtherRepo : Repo

        @DependencyGraph(AppScope::class)
        interface AppGraph {
          val repo: Repo
        }
        """,
      )

    assertTrue(result.diagnostics.joinToString { it.render() }, result.diagnostics.isEmpty())
    val repoBinding =
      result.bindings.asMap().values.single { it.typeKey.renderedType == "test.Repo" }
    assertEquals("RealRepo", repoBinding.implementationName)
  }

  fun testContributesBindingWithTypeUseQualifier() {
    val result =
      validate(
        """
        @Qualifier
        @Target(AnnotationTarget.TYPE, AnnotationTarget.VALUE_PARAMETER)
        annotation class Chosen

        interface Page<T>

        @Inject
        @ContributesBinding(AppScope::class, binding = binding<@Chosen Page<*>>())
        class RealPage : Page<String>

        @DependencyGraph(AppScope::class)
        interface AppGraph {
          @Chosen val page: Page<*>
        }
        """,
      )

    assertTrue(result.diagnostics.joinToString { it.render() }, result.diagnostics.isEmpty())
    assertTrue(
      result.bindings.asMap().keys.joinToString {
        it.render(short = false, includeQualifier = true)
      },
      result.bindings.any { key, _ ->
        key.renderedType == "test.Page<*>" &&
          key.qualifier?.classId?.shortClassName?.asString() == "Chosen"
      },
    )
  }

  fun testCustomIntoMapDoesNotImplyInjection() {
    project.setMetroOptions("custom-into-map" to "test/MapEntry")

    val result =
      validate(
        """
        import kotlin.reflect.KClass

        annotation class MapEntry(val scope: KClass<*>)
        interface Service

        @StringKey("service")
        @MapEntry(AppScope::class)
        class ServiceImpl : Service

        @DependencyGraph
        interface AppGraph {
          val implementation: ServiceImpl
        }
        """,
      )

    assertEquals(listOf(MetroDiagnosticId.MISSING_BINDING), result.diagnostics.map { it.id })
  }

  fun testCustomElementsIntoSetDoesNotImplyInjection() {
    project.setMetroOptions("custom-elements-into-set" to "test/SetElements")

    val result =
      validate(
        """
        import kotlin.reflect.KClass

        annotation class SetElements(val scope: KClass<*>)
        interface Service

        @SetElements(AppScope::class)
        class ServiceImpl : Service

        @DependencyGraph
        interface AppGraph {
          val implementation: ServiceImpl
        }
        """,
      )

    assertEquals(listOf(MetroDiagnosticId.MISSING_BINDING), result.diagnostics.map { it.id })
  }

  fun testCustomContributesIntoSetImpliesInjection() {
    project.setMetroOptions("custom-contributes-into-set" to "test/SetEntry")

    val result =
      validate(
        """
        import kotlin.reflect.KClass

        annotation class SetEntry(val scope: KClass<*>)
        interface Service

        @SetEntry(AppScope::class)
        class ServiceImpl : Service

        @DependencyGraph(AppScope::class)
        interface AppGraph {
          val implementation: ServiceImpl
          val services: Set<Service>
        }
        """,
      )

    assertTrue(result.diagnostics.joinToString { it.render() }, result.diagnostics.isEmpty())
  }

  fun testGeneratedContributionProviderDoesNotExposeItsImplementation() {
    project.setMetroOptions("generate-contribution-providers" to "true")

    val result =
      validate(
        """
        interface Service

        @Inject @ContributesBinding(AppScope::class)
        class ServiceImpl : Service

        @DependencyGraph(AppScope::class)
        interface AppGraph {
          val implementation: ServiceImpl
        }
        """,
      )

    assertEquals(listOf(MetroDiagnosticId.MISSING_BINDING), result.diagnostics.map { it.id })
    assertTrue(
      result.diagnostics.single().render(),
      "ServiceImpl" in result.diagnostics.single().render(),
    )
  }

  fun testGeneratedContributionProviderRequiresConstructorDependenciesOnly() {
    project.setMetroOptions("generate-contribution-providers" to "true")
    val file =
      myFixture.configureMetroFile(
        """
        interface Service
        interface MissingMember

        @Inject class ConstructorDependency

        @HasMemberInjections
        abstract class MemberBase {
          @Inject lateinit var member: MissingMember
        }

        @Inject @ContributesBinding(AppScope::class, binding = binding<Service>())
        class ServiceImpl(val constructorDependency: ConstructorDependency) : MemberBase(), Service

        @DependencyGraph(AppScope::class)
        interface AppGraph {
          val service: Service
        }
        """,
      )
    val index = project.service<MetroResolutionService>().awaitIndex(file)
    val graph = index.graphs.single()
    val result =
      project
        .service<MetroGraphValidationService>()
        .validate(file, index.contextsFor(graph).single())
        .requireCompleted()

    assertTrue(result.diagnostics.joinToString { it.render() }, result.diagnostics.isEmpty())
    assertTrue(result.bindings.any { key, _ -> key.renderedType == "test.ConstructorDependency" })
    assertFalse(result.bindings.any { key, _ -> key.renderedType == "test.MissingMember" })
    assertFalse(result.bindings.any { key, _ -> key.renderedType == "test.ServiceImpl" })

    val member = index.consumerEntryAt(file.declarationsIncludingNested().property("member"))!!
    assertTrue(index.resolveConsumer(member).perContext.isEmpty())
  }

  fun testGeneratedContributionProviderIgnoresSuspendMemberDependencies() {
    project.setMetroOptions(
      "generate-contribution-providers" to "true",
      "enable-suspend-providers" to "true",
    )

    val result =
      validate(
        """
        interface Service
        class SuspendMember

        @HasMemberInjections
        abstract class MemberBase {
          @Inject lateinit var member: SuspendMember
        }

        @Inject @ContributesBinding(AppScope::class, binding = binding<Service>())
        class ServiceImpl : MemberBase(), Service

        @DependencyGraph(AppScope::class)
        interface AppGraph {
          val service: Service

          @Provides suspend fun provideMember(): SuspendMember = SuspendMember()
        }
        """,
      )

    assertTrue(result.diagnostics.joinToString { it.render() }, result.diagnostics.isEmpty())
    assertFalse(result.bindings.any { key, _ -> key.renderedType == "test.SuspendMember" })
  }

  fun testGeneratedContributionProviderStillRequiresConstructorDependencies() {
    project.setMetroOptions("generate-contribution-providers" to "true")

    val result =
      validate(
        """
        interface Service
        interface MissingConstructorDependency

        @Inject @ContributesBinding(AppScope::class)
        class ServiceImpl(val dependency: MissingConstructorDependency) : Service

        @DependencyGraph(AppScope::class)
        interface AppGraph {
          val service: Service
        }
        """,
      )

    assertEquals(listOf(MetroDiagnosticId.MISSING_BINDING), result.diagnostics.map { it.id })
    assertTrue(
      result.diagnostics.single().render(),
      "MissingConstructorDependency" in result.diagnostics.single().render(),
    )
  }

  fun testExposedContributionProviderStillRequiresInjectedMembers() {
    project.setMetroOptions("generate-contribution-providers" to "true")

    val result =
      validate(
        """
        interface Service
        interface MissingMember

        @HasMemberInjections
        abstract class MemberBase {
          @Inject lateinit var member: MissingMember
        }

        @ExposeImplBinding
        @Inject
        @ContributesBinding(AppScope::class, binding = binding<Service>())
        class ServiceImpl : MemberBase(), Service

        @DependencyGraph(AppScope::class)
        interface AppGraph {
          val service: Service
        }
        """,
      )

    assertEquals(listOf(MetroDiagnosticId.MISSING_BINDING), result.diagnostics.map { it.id })
    assertTrue(
      result.diagnostics.single().render(),
      "MissingMember" in result.diagnostics.single().render(),
    )
  }

  fun testExposedContributionProviderRetainsItsImplementation() {
    project.setMetroOptions("generate-contribution-providers" to "true")

    val result =
      validate(
        """
        interface Service

        @ExposeImplBinding @Inject @ContributesBinding(AppScope::class)
        class ServiceImpl : Service

        @DependencyGraph(AppScope::class)
        interface AppGraph {
          val service: Service
          val implementation: ServiceImpl
        }
        """,
      )

    assertTrue(result.diagnostics.joinToString { it.render() }, result.diagnostics.isEmpty())
    assertTrue(result.bindings.any { key, _ -> key.renderedType == "test.ServiceImpl" })
  }

  fun testPrivateInjectConstructorRetainsItsContributedImplementation() {
    project.setMetroOptions("generate-contribution-providers" to "true")

    val result =
      validate(
        """
        interface Service

        @ContributesBinding(AppScope::class)
        class ServiceImpl @Inject private constructor() : Service

        @DependencyGraph(AppScope::class)
        interface AppGraph {
          val service: Service
          val implementation: ServiceImpl
        }
        """,
      )

    assertTrue(result.diagnostics.joinToString { it.render() }, result.diagnostics.isEmpty())
    assertTrue(result.bindings.any { key, _ -> key.renderedType == "test.ServiceImpl" })
  }

  fun testGeneratedContributionProvidersParticipateInAnvilRanks() {
    project.setMetroOptions(
      "generate-contribution-providers" to "true",
      "enable-dagger-anvil-interop" to "true",
      "custom-contributes-binding" to "test/RankedBinding",
    )

    val result =
      validate(
        """
        import kotlin.reflect.KClass

        annotation class RankedBinding(val scope: KClass<*>, val rank: Int = 0)

        interface Service

        @ExposeImplBinding @Inject @RankedBinding(AppScope::class, rank = 50)
        class LowerService : Service

        @Inject @RankedBinding(AppScope::class, rank = 100)
        class HigherService : Service

        @DependencyGraph(AppScope::class)
        interface AppGraph {
          val service: Service
        }
        """,
      )

    assertTrue(result.diagnostics.joinToString { it.render() }, result.diagnostics.isEmpty())
    var serviceBinding: KaBinding? = null
    result.bindings.forEach { key, binding ->
      if (key.renderedType == "test.Service") {
        serviceBinding = binding
      }
    }
    assertTrue(serviceBinding is KaBinding.Provided)
    assertEquals("HigherService", serviceBinding?.implementationName)
  }

  fun testGeneratedContributionProvidersParticipateInPrioritiesWithoutInterop() {
    project.setMetroOptions(
      "generate-contribution-providers" to "true",
      "custom-contributes-binding" to "test/PrioritizedBinding",
    )

    val result =
      validate(
        """
        import kotlin.reflect.KClass

        annotation class PrioritizedBinding(val scope: KClass<*>, val priority: Int)

        interface Service

        @Inject @PrioritizedBinding(AppScope::class, priority = 50)
        class LowerService : Service

        @Inject @PrioritizedBinding(AppScope::class, priority = 100)
        class HigherService : Service

        @DependencyGraph(AppScope::class)
        interface AppGraph {
          val service: Service
        }
        """,
      )

    assertTrue(result.diagnostics.joinToString { it.render() }, result.diagnostics.isEmpty())
    val serviceBinding =
      result.bindings.asMap().values.single {
        it.typeKey.renderedType == "test.Service"
      }
    assertTrue(serviceBinding is KaBinding.Provided)
    assertEquals("HigherService", serviceBinding.implementationName)
    assertEquals(100, serviceBinding.priority)
  }

  fun testContributionPriorityIgnoresInactiveScopes() {
    project.setMetroOptions("custom-contributes-binding" to "test/PrioritizedBinding")

    val result =
      validate(
        """
        import kotlin.reflect.KClass

        annotation class PrioritizedBinding(val scope: KClass<*>, val priority: Int)

        object OtherScope
        interface Service

        @Inject @PrioritizedBinding(OtherScope::class, priority = 100)
        class OtherService : Service

        @Inject @PrioritizedBinding(AppScope::class, priority = 10)
        class AppService : Service

        @DependencyGraph(AppScope::class)
        interface AppGraph {
          val service: Service
        }
        """,
      )

    assertTrue(result.diagnostics.joinToString { it.render() }, result.diagnostics.isEmpty())
    val serviceBinding =
      result.bindings.asMap().values.single { it.typeKey.renderedType == "test.Service" }
    assertEquals("AppService", serviceBinding.implementationName)
  }

  fun testContributedAssistedFactoryRetainsItsTargetsNonAssistedDependencies() {
    project.setMetroOptions("generate-contribution-providers" to "true")

    val result =
      validate(
        """
        interface PublicFactory {
          fun create(id: String): Widget
        }

        @Inject class RequiredDependency

        @AssistedInject
        class Widget(@Assisted val id: String, val dependency: RequiredDependency)

        @AssistedFactory @ContributesBinding(AppScope::class)
        interface WidgetFactory : PublicFactory {
          override fun create(id: String): Widget
        }

        @DependencyGraph(AppScope::class)
        interface AppGraph {
          val factory: PublicFactory
        }
        """,
      )

    assertTrue(result.diagnostics.joinToString { it.render() }, result.diagnostics.isEmpty())
    assertTrue(result.bindings.any { key, _ -> key.renderedType == "test.RequiredDependency" })
    assertTrue(result.bindings.any { key, _ -> key.renderedType == "test.WidgetFactory" })
  }

  fun testContributedInheritedFactoryAliasDiscoversNestedSourceFactoryWithoutLibraries() {
    val settings = MetroSettings.getInstance(project).state
    val previous = settings.resolveFromLibraries
    settings.resolveFromLibraries = false
    try {
      val file =
        myFixture.configureMetroFile(
          """
          @AssistedInject
          class Inner<T>(@Assisted val id: String, val value: T) {
            @AssistedFactory
            fun interface Factory<T> {
              fun create(id: String): Inner<T>
            }
          }

          @AssistedInject
          class Outer<T>(@Assisted val id: String, val inner: Inner.Factory<T>)

          interface PublicFactory<T> {
            fun create(id: String): Outer<T>
          }

          @AssistedFactory @ContributesBinding(AppScope::class)
          interface ContributedFactory : PublicFactory<Int>

          @DependencyGraph(AppScope::class)
          interface AppGraph {
            val factory: PublicFactory<Int>

            @Provides fun provideInt(): Int = 1
          }
          """,
        )
      val index = project.service<MetroResolutionService>().awaitIndex(file)
      // The concrete factory is reached through the contribution's Alias binding, not a source
      // consumer that directly requests ContributedFactory or Inner.Factory<Int>.
      assertTrue(index.consumers.none { it.key.renderedType == "test.ContributedFactory" })
      assertTrue(index.consumers.none { it.key.renderedType == "test.Inner.Factory<kotlin.Int>" })
      val graph = index.graphs.single { it.name == "AppGraph" }
      val result =
        project
          .service<MetroGraphValidationService>()
          .validate(file, index.contextsFor(graph).single())
          .requireCompleted()

      assertTrue(result.diagnostics.joinToString { it.render() }, result.diagnostics.isEmpty())
      assertTrue(
        result.bindings.any { key, binding ->
          key.renderedType == "test.PublicFactory<kotlin.Int>" && binding is KaBinding.Alias
        },
      )
      val factoryTypes =
        result.bindings.asMap().values.filterIsInstance<KaBinding.AssistedFactory>().map {
          it.typeKey.renderedType
        }
      assertEquals(
        setOf("test.ContributedFactory", "test.Inner.Factory<kotlin.Int>"),
        factoryTypes.toSet(),
      )
      assertTrue(result.bindings.any { key, _ -> key.renderedType == "kotlin.Int" })
    } finally {
      settings.resolveFromLibraries = previous
    }
  }

  fun testCompanionObjectProvidesBelongToTheirContainer() {
    val result =
      validate(
        """
        interface Api

        interface ApiProviders {
          companion object {
            @Provides fun provideApi(): Api = object : Api {}
          }
        }

        @DependencyGraph(bindingContainers = [ApiProviders::class])
        interface AppGraph {
          val api: Api
        }
        """,
      )
    assertTrue(result.diagnostics.joinToString { it.render() }, result.diagnostics.isEmpty())
  }

  fun testGraphSupertypeMembersMergeIntoTheGraph() {
    val result =
      validate(
        """
        interface Json

        interface BaseGraph {
          val baseJson: Json

          @Provides fun provideJson(): Json = object : Json {}
        }

        @DependencyGraph
        interface AppGraph : BaseGraph {
          val json: Json
        }
        """,
      )
    assertTrue(result.diagnostics.joinToString { it.render() }, result.diagnostics.isEmpty())
    // Both the graph's own accessor and the supertype's accessor resolve to the supertype provider
    assertTrue(result.topology!!.sortedKeys.any { it.renderedType == "test.Json" })
  }

  fun testGenericGraphSupertypeAccessorsUseConcreteTypes() {
    val result =
      validate(
        """
        @Inject class Service

        interface BaseGraph<T> {
          val service: T
        }

        @DependencyGraph
        interface AppGraph : BaseGraph<Service>
        """,
      )

    assertTrue(result.diagnostics.joinToString { it.render() }, result.diagnostics.isEmpty())
    assertTrue(result.topology!!.sortedKeys.any { it.renderedType == "test.Service" })
  }

  fun testGenericSupertypeProvidersAreSpecializedPerGraph() {
    val file =
      myFixture.configureMetroFile(
        """
        interface GenericBase<T> {
          val value: T

          @Provides fun provideValue(): T = error("unused")
        }

        @DependencyGraph
        interface StringGraph : GenericBase<String>

        @DependencyGraph
        interface IntGraph : GenericBase<Int>
        """,
      )
    val index = project.service<MetroResolutionService>().awaitIndex(file)
    val service = project.service<MetroGraphValidationService>()
    for ([graphName, expectedType] in
      listOf("StringGraph" to "kotlin.String", "IntGraph" to "kotlin.Int")) {
      val graph = index.graphs.single { it.name == graphName }
      val context = index.contextsFor(graph).single()
      val queryContext = checkNotNull(index.queryContext(context))
      val indexedProvidedTypes =
        index.bindingsInContext(queryContext).filterIsInstance<KaBinding.Provided>().map {
          it.typeKey.renderedType
        }
      assertEquals(listOf(expectedType), indexedProvidedTypes)
      val result = service.validate(file, context).requireCompleted()

      assertTrue(result.diagnostics.joinToString { it.render() }, result.diagnostics.isEmpty())
      val providedTypes = mutableListOf<String>()
      result.bindings.forEach { key, binding ->
        if (binding is KaBinding.Provided) {
          providedTypes += key.renderedType
        }
      }
      assertEquals(listOf(expectedType), providedTypes)
    }
  }

  fun testGenericSupertypeProvidersWithConcreteReturnDoNotKeepRawParameters() {
    val file =
      myFixture.configureMetroFile(
        """
        interface GenericBase<T> {
          @Provides fun provideText(value: T): String = value.toString()
        }

        @DependencyGraph
        interface IntGraph : GenericBase<Int> {
          val text: String

          @Provides fun provideInt(): Int = 1
        }

        @DependencyGraph
        interface BooleanGraph : GenericBase<Boolean> {
          val text: String

          @Provides fun provideBoolean(): Boolean = true
        }
        """,
      )
    val index = project.service<MetroResolutionService>().awaitIndex(file)
    val validation = project.service<MetroGraphValidationService>()

    for ([graphName, expectedParameterType] in
      listOf("IntGraph" to "kotlin.Int", "BooleanGraph" to "kotlin.Boolean")) {
      val graph = index.graphs.single { it.name == graphName }
      val result = validation.validate(file, index.contextsFor(graph).single()).requireCompleted()
      assertTrue(result.diagnostics.joinToString { it.render() }, result.diagnostics.isEmpty())
      val stringBindings = mutableListOf<KaBinding>()
      result.bindings.forEach { key, binding ->
        if (key.renderedType == "kotlin.String") stringBindings += binding
      }
      assertEquals(1, stringBindings.size)
      assertEquals(
        expectedParameterType,
        stringBindings.single().dependencies.single().typeKey.renderedType,
      )
    }

    val parameter = file.declarationsIncludingNested().parameter("value")
    val consumers = index.consumerEntriesAt(parameter)
    assertEquals(
      setOf("kotlin.Int", "kotlin.Boolean"),
      consumers.mapTo(mutableSetOf()) { it.key.renderedType },
    )
    assertEquals(
      setOf("IntGraph", "BooleanGraph"),
      consumers.mapTo(mutableSetOf()) { consumer ->
        index.resolveConsumer(consumer).perContext.keys.single().graph.name
      },
    )
    assertNull(index.consumerEntryAt(parameter))
  }

  fun testGenericSupertypeBindsWithConcreteReturnDoesNotKeepRawBinding() {
    val result =
      validate(
        """
        interface Service
        @Inject class RealService : Service

        interface GenericBase<T : Service> {
          @Binds fun bindService(value: T): Service
        }

        @DependencyGraph
        interface AppGraph : GenericBase<RealService> {
          val service: Service
        }
        """,
      )

    assertTrue(result.diagnostics.joinToString { it.render() }, result.diagnostics.isEmpty())
    assertTrue(result.bindings.any { key, _ -> key.renderedType == "test.RealService" })
  }

  fun testGenericSupertypeBindsReceiverUsesItsConcreteDependency() {
    val file =
      myFixture.configureMetroFile(
        """
        interface Service
        @Inject class RealService : Service

        interface GenericBase<T : Service> {
          @Binds val T.boundService: Service
        }

        @DependencyGraph
        interface AppGraph : GenericBase<RealService> {
          val service: Service
        }
        """,
      )
    val index = project.service<MetroResolutionService>().awaitIndex(file)
    val graph = index.graphs.single { it.name == "AppGraph" }
    val result =
      project
        .service<MetroGraphValidationService>()
        .validate(file, index.contextsFor(graph).single())
        .requireCompleted()

    assertTrue(result.diagnostics.joinToString { it.render() }, result.diagnostics.isEmpty())
    val receiver =
      file.declarationsIncludingNested().property("boundService").receiverTypeReference!!
    val consumer = checkNotNull(index.consumerEntryAt(receiver))
    assertEquals("test.RealService", consumer.key.renderedType)
    assertEquals(graph.declarationId, consumer.graphId)
  }

  fun testSourceGenericAssistedFactoriesUseConcreteRequestedTypes() {
    val result =
      validate(
        """
        @AssistedInject
        class Example<T>(@Assisted val input: T, val dependency: T) {
          @AssistedFactory
          fun interface Factory<T> {
            fun create(input: T): Example<T>
          }

          @AssistedFactory
          fun interface Factory2 {
            fun create(input: Int): Example<Int>
          }
        }

        @AssistedInject
        class Different<T, R>(@Assisted val input: T, val dependency: R) {
          @AssistedFactory
          fun interface Factory<T, R> {
            fun create(input: T): Different<T, R>
          }

          @AssistedFactory
          fun interface Factory2<T> {
            fun create(input: Int): Different<Int, T>
          }
        }

        interface BaseFactory<T> {
          fun create(input: T): Example<T>
        }

        @AssistedFactory
        interface InheritedFactory<T> : BaseFactory<T>

        @DependencyGraph
        interface AppGraph {
          val first: Example.Factory<Int>
          val second: Example.Factory2
          val third: Different.Factory<Int, String>
          val fourth: Different.Factory2<String>
          val inherited: InheritedFactory<Int>

          @Provides fun provideInt(): Int = 1
          @Provides fun provideString(): String = "ready"
        }
        """,
      )

    assertTrue(result.diagnostics.joinToString { it.render() }, result.diagnostics.isEmpty())
    val factories = mutableListOf<KaBinding.AssistedFactory>()
    result.bindings.forEach { _, binding ->
      if (binding is KaBinding.AssistedFactory) factories += binding
    }
    assertEquals(5, factories.size)
    assertEquals(
      setOf("kotlin.Int", "kotlin.String"),
      factories.flatMapTo(mutableSetOf()) { factory ->
        factory.targetConstructorDependencies.map { it.typeKey.renderedType }
      },
    )
    assertTrue(factories.none { it.targetTypeKey?.renderedType?.contains("<T") == true })
  }

  fun testGenericAssistedFactoryRequestedFromInjectedConstructorInAnotherFile() {
    myFixture.addFileToProject(
      "test/GenericFactory.kt",
      """
      package test

      import dev.zacsweers.metro.*

      @AssistedInject
      class Example<T>(@Assisted val id: String, val dependency: T) {
        @AssistedFactory
        fun interface Factory<T> {
          fun create(id: String): Example<T>
        }
      }
      """
        .trimIndent(),
    )
    val graph =
      myFixture.configureMetroFile(
        """
        @Inject class Consumer(val factory: Example.Factory<Int>)

        @DependencyGraph
        interface AppGraph {
          val consumer: Consumer

          @Provides fun provideInt(): Int = 1
        }
        """,
      )
    PsiDocumentManager.getInstance(project).commitAllDocuments()
    val index = project.service<MetroResolutionService>().awaitIndex(graph)
    val declaration = index.graphs.single { it.name == "AppGraph" }
    val result =
      project
        .service<MetroGraphValidationService>()
        .validate(graph, index.contextsFor(declaration).single())
        .requireCompleted()

    assertTrue(result.diagnostics.joinToString { it.render() }, result.diagnostics.isEmpty())
    assertTrue(
      result.bindings.any { key, _ -> key.renderedType == "test.Example.Factory<kotlin.Int>" },
    )
    assertTrue(result.bindings.any { key, _ -> key.renderedType == "kotlin.Int" })
  }

  fun testWrappedGenericAssistedFactoryRequestsUseConcreteTypes() {
    val result =
      validate(
        """
        @AssistedInject
        class Example<T>(@Assisted val id: String, val dependency: T) {
          @AssistedFactory
          fun interface Factory<T> {
            fun create(id: String): Example<T>
          }
        }

        @Inject class Consumer(val factory: Provider<Example.Factory<Int>>)

        @DependencyGraph
        interface AppGraph {
          val factory: Provider<Example.Factory<String>>
          val consumer: Consumer

          @Provides fun provideInt(): Int = 1
          @Provides fun provideString(): String = "ready"
        }
        """,
      )

    assertTrue(result.diagnostics.joinToString { it.render() }, result.diagnostics.isEmpty())
    assertTrue(
      result.bindings.any { key, _ -> key.renderedType == "test.Example.Factory<kotlin.Int>" },
    )
    assertTrue(
      result.bindings.any { key, _ -> key.renderedType == "test.Example.Factory<kotlin.String>" },
    )
  }

  fun testUnusedExpandingGenericAssistedFactoryDoesNotPreventValidation() {
    module.addKotlinStdlibLibrary()
    val result =
      validate(
        """
        @AssistedInject
        class Node<T>(@Assisted val id: String, val next: Factory<List<T>>) {
          @AssistedFactory
          fun interface Factory<T> {
            fun create(id: String): Node<T>
          }
        }

        @DependencyGraph
        interface AppGraph {
          val text: String

          @Provides fun provideText(): String = "ready"
        }
        """,
      )

    assertTrue(result.diagnostics.joinToString { it.render() }, result.diagnostics.isEmpty())
    assertTrue(result.bindings.asMap().values.none { it is KaBinding.AssistedFactory })
  }

  fun testSourceGenericConstructorUsesConcreteDependenciesWithoutLibraries() {
    val result =
      validateWithoutLibraryResolution(
        """
      @Inject class Payload
      @HasMemberInjections abstract class Base<T : Any> {
        @Inject lateinit var inherited: T
      }
      @Inject class Box<T : Any>(val value: T) : Base<T>()
      @DependencyGraph interface AppGraph { val box: Box<Payload> }
      """,
      )
    assertTrue(result.diagnostics.joinToString { it.render() }, result.diagnostics.isEmpty())
    val box =
      result.bindings.asMap().values.filterIsInstance<KaBinding.ConstructorInjected>().single {
        it.implementationName == "Box"
      }
    assertEquals("test.Box<test.Payload>", box.typeKey.renderedType)
    assertEquals(
      listOf("test.Payload"),
      box.constructorDependencies.map { it.typeKey.renderedType },
    )
    assertEquals(listOf("test.Payload"), box.memberDependencies.map { it.typeKey.renderedType })
  }

  fun testSourceGenericConstructorKeepsNestedStarProjection() {
    module.addKotlinStdlibLibrary()
    val result =
      validateWithoutLibraryResolution(
        """
      @Inject class Box<T>(val value: T)
      @DependencyGraph interface AppGraph {
        val box: Box<List<*>>
        @Provides fun values(): List<*> = emptyList<Any>()
      }
      """,
      )
    assertTrue(result.diagnostics.joinToString { it.render() }, result.diagnostics.isEmpty())
    val box =
      result.bindings.asMap().values.filterIsInstance<KaBinding.ConstructorInjected>().single()
    assertEquals(
      "kotlin.collections.List<*>",
      box.constructorDependencies.single().typeKey.renderedType,
    )
  }

  fun testSourceGenericConstructorReachesBinaryDependencies() {
    module.withMetroLibFixtureLibrary {
      val result =
        validate(
          """
        import libtest.LibRegistry
        @Inject class Box<T>(val value: T)
        @DependencyGraph interface AppGraph { val box: Box<LibRegistry> }
        """,
        )
      assertTrue(result.diagnostics.joinToString { it.render() }, result.diagnostics.isEmpty())
      assertTrue(
        result.bindings.asMap().values.any { it is KaBinding.ConstructorInjected && it.isObject },
      )
    }
  }

  fun testSourceObjectProvidesItsInstanceWithoutLibraries() {
    myFixture.addFileToProject("test/Registry.kt", "package test; object Registry")
    val result =
      validateWithoutLibraryResolution(
        """
      @DependencyGraph interface AppGraph { val registry: Registry }
      """,
      )
    assertTrue(result.diagnostics.joinToString { it.render() }, result.diagnostics.isEmpty())
    val binding =
      result.bindings.asMap().values.filterIsInstance<KaBinding.ConstructorInjected>().single()
    assertTrue(binding.isObject)
    assertTrue(binding.dependencies.isEmpty())
  }

  fun testSourceClassDoesNotSatisfyNullableRequest() {
    val result =
      validateWithoutLibraryResolution(
        """
      @Inject class Client
      @DependencyGraph interface AppGraph { val client: Client? }
      """,
      )
    assertTrue(result.diagnostics.any { it.id == MetroDiagnosticId.MISSING_BINDING })
  }

  fun testGrowingSourceConstructorReportsIncompleteAnalysis() {
    module.addKotlinStdlibLibrary()
    val result =
      validateResult(
        """
      @Inject class Growing<T>(val next: Growing<List<T>>)
      @DependencyGraph interface AppGraph { val node: Growing<Int> }
      """,
      )
    assertTrue(result.javaClass.simpleName, result is KaGraphValidationResult.Incomplete)
  }

  fun testBinaryImplicitClassDoesNotSatisfyNullableRequest() {
    module.withMetroLibFixtureLibrary {
      val result =
        validate(
          """
        import libtest.LibClientWithDeps

        @DependencyGraph(AppScope::class) interface AppGraph {
          val client: LibClientWithDeps?
        }
        """,
        )
      assertTrue(result.diagnostics.any { it.id == MetroDiagnosticId.MISSING_BINDING })
    }
  }

  fun testExplicitNullableBinaryClassBindingStillResolves() {
    module.withMetroLibFixtureLibrary {
      val result =
        validate(
          """
        import libtest.LibClientWithDeps

        @DependencyGraph interface AppGraph {
          val client: LibClientWithDeps?
          @Provides fun client(): LibClientWithDeps? = null
        }
        """,
        )
      assertTrue(result.diagnostics.joinToString { it.render() }, result.diagnostics.isEmpty())
    }
  }

  fun testBinaryObjectProvidesItsOwnInstance() {
    module.withMetroLibFixtureLibrary {
      val result =
        validate(
          """
        import libtest.LibRegistry

        @DependencyGraph interface AppGraph { val registry: LibRegistry }
        """,
        )
      assertTrue(result.diagnostics.joinToString { it.render() }, result.diagnostics.isEmpty())
      val objectBinding =
        result.bindings.asMap().values.filterIsInstance<KaBinding.ConstructorInjected>().single()
      assertTrue(objectBinding.isObject)
      assertTrue(objectBinding.dependencies.isEmpty())
      assertNull(objectBinding.scope)
    }
  }

  fun testGrowingBinaryConstructorReportsIncompleteAnalysis() {
    module.addKotlinStdlibLibrary()
    module.withMetroLibFixtureLibrary {
      val result =
        validateResult(
          """
        import libtest.LibGrowingNode

        @DependencyGraph interface AppGraph {
          val node: LibGrowingNode<Int>
        }
        """,
        )

      assertTrue(result.javaClass.simpleName, result is KaGraphValidationResult.Incomplete)
      result as KaGraphValidationResult.Incomplete
      assertTrue(result.reason.contains("LibGrowingNode"))
    }
  }

  fun testExplicitProviderTerminatesGrowingBinaryConstructor() {
    module.addKotlinStdlibLibrary()
    module.withMetroLibFixtureLibrary {
      val result =
        validate(
          """
        import libtest.LibGrowingNode

        @DependencyGraph interface AppGraph {
          val node: LibGrowingNode<Int>

          @Provides fun terminal(): LibGrowingNode<List<List<Int>>> = error("unused")
        }
        """,
        )

      assertTrue(result.diagnostics.joinToString { it.render() }, result.diagnostics.isEmpty())
      val nodes = result.bindings.asMap().values.filterIsInstance<KaBinding.ConstructorInjected>()
      assertEquals(2, nodes.size)
    }
  }

  fun testExpandingGenericAssistedFactoryReportsIncompleteAnalysis() {
    module.addKotlinStdlibLibrary()
    val result =
      validateResult(
        """
        @AssistedInject
        class Node<T>(@Assisted val id: String, val next: Factory<List<T>>) {
          @AssistedFactory
          fun interface Factory<T> {
            fun create(id: String): Node<T>
          }
        }

        @DependencyGraph
        interface AppGraph {
          val factory: Node.Factory<Int>
        }
        """,
      )

    assertTrue(result.javaClass.simpleName, result is KaGraphValidationResult.Incomplete)
    result as KaGraphValidationResult.Incomplete
    assertTrue(result.reason.isNotBlank())
  }

  fun testExponentiallyGrowingAssistedFactoryReportsIncompleteAnalysis() {
    module.addKotlinStdlibLibrary()
    val result =
      validateResult(
        """
        @AssistedInject
        class Node<T>(@Assisted val id: String, val next: Factory<Pair<T, T>>) {
          @AssistedFactory
          fun interface Factory<T> {
            fun create(id: String): Node<T>
          }
        }

        @DependencyGraph
        interface AppGraph {
          val factory: Node.Factory<Int>
        }
        """,
      )

    assertTrue(result.javaClass.simpleName, result is KaGraphValidationResult.Incomplete)
    result as KaGraphValidationResult.Incomplete
    assertTrue(result.reason.isNotBlank())
  }

  fun testAlternatingSourceAndBinaryFactoryExpansionReportsIncompleteAnalysis() {
    module.addKotlinStdlibLibrary()
    module.withMetroLibFixtureLibrary {
      val result =
        validateResult(
          """
          import libtest.LibGenericAssistedExample

          @AssistedInject
          class Node<T>(
            @Assisted val id: String,
            val next: LibGenericAssistedExample.Factory<Node.Factory<List<T>>>,
          ) {
            @AssistedFactory
            fun interface Factory<T> {
              fun create(id: String): Node<T>
            }
          }

          @DependencyGraph
          interface AppGraph {
            val factory: Node.Factory<Int>
          }
          """,
        )

      assertTrue(result.javaClass.simpleName, result is KaGraphValidationResult.Incomplete)
      result as KaGraphValidationResult.Incomplete
      assertTrue(result.reason.isNotBlank())
    }
  }

  fun testExplicitFactoryProviderTerminatesGenericExpansion() {
    module.addKotlinStdlibLibrary()
    val result =
      validate(
        """
        @AssistedInject
        class Node<T>(@Assisted val id: String, val next: Factory<List<T>>) {
          @AssistedFactory
          fun interface Factory<T> {
            fun create(id: String): Node<T>
          }
        }

        @DependencyGraph
        interface AppGraph {
          val factory: Node.Factory<Int>

          @Provides
          fun terminalFactory(): Node.Factory<List<List<List<Int>>>> = error("unused")
        }
        """,
      )

    assertTrue(result.diagnostics.joinToString { it.render() }, result.diagnostics.isEmpty())
    val factories = result.bindings.asMap().values.filterIsInstance<KaBinding.AssistedFactory>()
    assertEquals(
      setOf(
        "test.Node.Factory<kotlin.Int>",
        "test.Node.Factory<kotlin.collections.List<kotlin.Int>>",
        "test.Node.Factory<kotlin.collections.List<kotlin.collections.List<kotlin.Int>>>",
      ),
      factories.mapTo(mutableSetOf()) { it.typeKey.renderedType },
    )
    val terminalType =
      "test.Node.Factory<kotlin.collections.List<kotlin.collections.List<kotlin.collections.List<kotlin.Int>>>>"
    assertTrue(
      result.bindings.any { key, binding ->
        key.renderedType == terminalType && binding is KaBinding.Provided
      },
    )
  }

  fun testDefaultedExpandingFactoryDependencyStillReportsIncompleteAnalysis() {
    module.addKotlinStdlibLibrary()
    val result =
      validateResult(
        """
        @AssistedInject
        class Node<T>(
          @Assisted val id: String,
          val next: Factory<List<T>> = error("unused"),
        ) {
          @AssistedFactory
          fun interface Factory<T> {
            fun create(id: String): Node<T>
          }
        }

        @DependencyGraph
        interface AppGraph {
          val factory: Node.Factory<Int>
        }
        """,
      )

    // A default only permits an absent binding. The implicit factory exists, so a truncated
    // expansion cannot be treated as absence or successful validation.
    assertTrue(result.javaClass.simpleName, result is KaGraphValidationResult.Incomplete)
    result as KaGraphValidationResult.Incomplete
    assertTrue(result.reason.isNotBlank())
  }

  fun testIncompleteExtensionPreventsSuccessfulParentValidationAndIsCached() {
    module.addKotlinStdlibLibrary()
    val file =
      myFixture.configureMetroFile(
        """
        @AssistedInject
        class Node<T>(@Assisted val id: String, val next: Factory<List<T>>) {
          @AssistedFactory
          fun interface Factory<T> {
            fun create(id: String): Node<T>
          }
        }

        @GraphExtension
        interface ChildGraph {
          val factory: Node.Factory<Int>
        }

        @DependencyGraph
        interface AppGraph {
          val child: ChildGraph
        }
        """,
      )
    val index = refreshedIndex(file)
    val parent = index.graphs.single { it.name == "AppGraph" }
    val child = index.graphs.single { it.name == "ChildGraph" }
    val parentContext = index.contextsFor(parent).single()
    val childContext = index.contextsFor(child).single()
    val service = project.service<MetroGraphValidationService>()

    val parentResult = service.validate(file, parentContext)
    assertTrue(
      parentResult.javaClass.simpleName,
      parentResult is KaGraphValidationResult.Incomplete,
    )
    parentResult as KaGraphValidationResult.Incomplete
    assertTrue(parentResult.reason, "ChildGraph" in parentResult.reason)

    val cachedChild = checkNotNull(service.cachedResult(file, childContext))
    val childResult = cachedChild.result
    assertTrue(childResult.javaClass.simpleName, childResult is KaGraphValidationResult.Incomplete)
    assertFalse(cachedChild.stale)
    assertSame(childResult, service.validate(file, childContext))
    assertSame(parentResult, service.validate(file, parentContext))
    assertSame(parentResult, checkNotNull(service.cachedResult(file, parentContext)).result)
  }

  fun testGenericAssistedFactoryWithConstantTypeResetCompletes() {
    val result =
      validate(
        """
        @AssistedInject
        class Node<T>(@Assisted val id: String, val next: Factory<String>) {
          @AssistedFactory
          fun interface Factory<T> {
            fun create(id: String): Node<T>
          }
        }

        @DependencyGraph
        interface AppGraph {
          val factory: Node.Factory<Int>
        }
        """,
      )

    assertTrue(result.diagnostics.joinToString { it.render() }, result.diagnostics.isEmpty())
    val factoryTypes =
      result.bindings.asMap().values.filterIsInstance<KaBinding.AssistedFactory>().map {
        it.typeKey.renderedType
      }
    assertEquals(
      setOf("test.Node.Factory<kotlin.Int>", "test.Node.Factory<kotlin.String>"),
      factoryTypes.toSet(),
    )
  }

  fun testGenericAssistedFactoryWithPermutedTypeParametersCompletes() {
    val result =
      validate(
        """
        @AssistedInject
        class Node<A, B>(@Assisted val id: String, val next: Factory<B, A>) {
          @AssistedFactory
          fun interface Factory<A, B> {
            fun create(id: String): Node<A, B>
          }
        }

        @DependencyGraph
        interface AppGraph {
          val factory: Node.Factory<Int, String>
        }
        """,
      )

    assertTrue(result.diagnostics.joinToString { it.render() }, result.diagnostics.isEmpty())
    val factoryTypes =
      result.bindings.asMap().values.filterIsInstance<KaBinding.AssistedFactory>().map {
        it.typeKey.renderedType
      }
    assertEquals(
      setOf(
        "test.Node.Factory<kotlin.Int, kotlin.String>",
        "test.Node.Factory<kotlin.String, kotlin.Int>",
      ),
      factoryTypes.toSet(),
    )
  }

  fun testNestedGenericAssistedFactoriesUseConcreteDependenciesTransitively() {
    val result =
      validateWithoutLibraryResolution(
        """
        @Qualifier annotation class Chosen

        @AssistedInject
        class Inner<T>(@Assisted val id: String, @Chosen val value: T) {
          @AssistedFactory
          fun interface Factory<T> {
            fun create(id: String): Inner<T>
          }
        }

        @AssistedInject
        class Middle<T>(@Assisted val id: String, val inner: Provider<Inner.Factory<T>>) {
          @AssistedFactory
          fun interface Factory<T> {
            fun create(id: String): Middle<T>
          }
        }

        @AssistedInject
        class Outer<T>(@Assisted val id: String, val middle: Middle.Factory<T>) {
          @AssistedFactory
          fun interface Factory<T> {
            fun create(id: String): Outer<T>
          }
        }

        @DependencyGraph
        interface AppGraph {
          val factory: Outer.Factory<Int>

          @Provides @Chosen fun provideInt(): Int = 1
        }
        """,
      )

    assertTrue(result.diagnostics.joinToString { it.render() }, result.diagnostics.isEmpty())
    val factoryTypes =
      result.bindings.asMap().values.filterIsInstance<KaBinding.AssistedFactory>().map {
        it.typeKey.renderedType
      }
    assertEquals(
      setOf(
        "test.Inner.Factory<kotlin.Int>",
        "test.Middle.Factory<kotlin.Int>",
        "test.Outer.Factory<kotlin.Int>",
      ),
      factoryTypes.toSet(),
    )
  }

  fun testMutuallyDependentGenericAssistedFactoriesDoNotRecurseIndefinitely() {
    val result =
      validateWithoutLibraryResolution(
        """
        @AssistedInject
        class Left<T>(@Assisted val id: String, val right: Right.Factory<T>) {
          @AssistedFactory
          fun interface Factory<T> {
            fun create(id: String): Left<T>
          }
        }

        @AssistedInject
        class Right<T>(@Assisted val id: String, val left: Provider<Left.Factory<T>>) {
          @AssistedFactory
          fun interface Factory<T> {
            fun create(id: String): Right<T>
          }
        }

        @DependencyGraph
        interface AppGraph {
          val factory: Left.Factory<Int>
        }
        """,
      )

    assertTrue(result.diagnostics.joinToString { it.render() }, result.diagnostics.isEmpty())
    assertEquals(
      2,
      result.bindings.asMap().values.filterIsInstance<KaBinding.AssistedFactory>().size,
    )
  }

  fun testIncludedGenericContainerFactoryConsumersResolveWithoutLibraries() {
    val result =
      validateWithoutLibraryResolution(
        """
        interface ReceiverFactory
        interface AliasFactory
        class ParameterResult

        @AssistedInject
        class Widget<T>(@Assisted val id: String, val value: T) {
          @AssistedFactory
          fun interface Factory<T> : ReceiverFactory, AliasFactory {
            fun create(id: String): Widget<T>
          }
        }

        @BindingContainer
        interface FactoryBindings<P, R, A> {
          @Provides
          fun parameter(factory: Widget.Factory<P>): ParameterResult = ParameterResult()

          @Binds val Widget.Factory<R>.receiver: ReceiverFactory

          @Binds fun alias(factory: Widget.Factory<A>): AliasFactory
        }

        @DependencyGraph
        interface AppGraph {
          val parameter: ParameterResult
          val receiver: ReceiverFactory
          val alias: AliasFactory

          @Provides fun provideInt(): Int = 1
          @Provides fun provideString(): String = "ready"
          @Provides fun provideBoolean(): Boolean = true

          @DependencyGraph.Factory
          interface Factory {
            fun create(@Includes bindings: FactoryBindings<Int, String, Boolean>): AppGraph
          }
        }
        """,
      )

    assertTrue(result.diagnostics.joinToString { it.render() }, result.diagnostics.isEmpty())
    val factoryTypes =
      result.bindings.asMap().values.filterIsInstance<KaBinding.AssistedFactory>().map {
        it.typeKey.renderedType
      }
    assertEquals(
      setOf(
        "test.Widget.Factory<kotlin.Int>",
        "test.Widget.Factory<kotlin.String>",
        "test.Widget.Factory<kotlin.Boolean>",
      ),
      factoryTypes.toSet(),
    )
  }

  fun testGenericGraphInjectorSpecializesFactoryTypedInheritedMembers() {
    val result =
      validate(
        """
        @AssistedInject
        class Widget<T>(@Assisted val id: String, val value: T) {
          @AssistedFactory
          fun interface Factory<T> {
            fun create(id: String): Widget<T>
          }
        }

        @HasMemberInjections
        open class MemberBase<T> {
          @Inject lateinit var factory: Widget.Factory<T>
        }

        class Target<T> : MemberBase<T>()

        @DependencyGraph
        interface AppGraph {
          fun inject(target: Target<Int>)

          @Provides fun provideInt(): Int = 1
        }
        """,
      )

    assertTrue(result.diagnostics.joinToString { it.render() }, result.diagnostics.isEmpty())
    assertTrue(
      result.bindings.any { key, _ ->
        key.renderedType == "test.Widget.Factory<kotlin.Int>"
      },
    )
  }

  fun testGenericAssistedFactoryPreservesQualifiedSuspendDependencies() {
    project.setMetroOptions("enable-suspend-providers" to "true")

    val result =
      validate(
        """
        @Qualifier annotation class Endpoint

        @AssistedInject
        class Example<T>(@Assisted val id: String, @Endpoint val dependency: T) {
          @AssistedFactory
          interface Factory<T> {
            suspend fun create(id: String): Example<T>
          }
        }

        @DependencyGraph
        interface AppGraph {
          val factory: Example.Factory<Int>

          @Provides @Endpoint suspend fun provideInt(): Int = 1
        }
        """,
      )

    assertTrue(result.diagnostics.joinToString { it.render() }, result.diagnostics.isEmpty())
    val factories = mutableListOf<KaBinding.AssistedFactory>()
    result.bindings.forEach { _, binding ->
      if (binding is KaBinding.AssistedFactory) factories += binding
    }
    val factory = factories.single()
    assertTrue(factory.factoryFunctionIsSuspend)
    assertEquals("kotlin.Int", factory.targetConstructorDependencies.single().typeKey.renderedType)
    assertNotNull(factory.targetConstructorDependencies.single().typeKey.qualifier)
  }

  fun testGenericGraphInjectorSpecializesInheritedMemberDependencies() {
    val result =
      validate(
        """
        @HasMemberInjections
        open class MemberBase<T> {
          @Inject lateinit var dependency: T
        }

        class Target<T> : MemberBase<T>()

        @DependencyGraph
        interface AppGraph {
          fun inject(target: Target<String>)

          @Provides fun provideString(): String = "ready"
        }
        """,
      )

    assertTrue(result.diagnostics.joinToString { it.render() }, result.diagnostics.isEmpty())
    assertTrue(result.bindings.any { key, _ -> key.renderedType == "kotlin.String" })
  }

  fun testGraphIndexTracksChangesToUnannotatedSupertypeFiles() {
    val base =
      myFixture.addFileToProject(
        "test/BaseGraph.kt",
        """
        package test

        interface BaseGraph {
          val original: String
        }
        """
          .trimIndent(),
      ) as KtFile
    val graph = myFixture.configureMetroFile("@DependencyGraph interface AppGraph : BaseGraph")
    val service = project.service<MetroResolutionService>()
    assertEquals(
      listOf("kotlin.String"),
      service.awaitIndex(graph).consumers.map { it.key.renderedType },
    )

    val document = checkNotNull(PsiDocumentManager.getInstance(project).getDocument(base))
    WriteCommandAction.runWriteCommandAction(project) {
      document.setText(
        """
        package test

        interface BaseGraph {
          val replacement: Int
        }
        """
          .trimIndent(),
      )
    }
    PsiDocumentManager.getInstance(project).commitAllDocuments()

    assertEquals(
      listOf("kotlin.Int"),
      service.awaitIndex(graph).consumers.map { it.key.renderedType },
    )
  }

  fun testSameFqnGraphsInDifferentFilesDoNotShareResults() {
    val source =
      """
      package test

      import dev.zacsweers.metro.*

      @DependencyGraph interface AppGraph
      """
        .trimIndent()
    val fileA = myFixture.addFileToProject("a/Graphs.kt", source)
    myFixture.addFileToProject("b/Graphs.kt", source)
    // Project-file fixtures can leave the second document uncommitted.
    PsiDocumentManager.getInstance(project).commitAllDocuments()

    val index = project.service<MetroResolutionService>().awaitIndex(fileA)
    val graphs = index.graphs.filter { it.classId?.asFqNameString() == "test.AppGraph" }
    assertEquals(2, graphs.size)
    val [graphA, graphB] = graphs

    val validationService = project.service<MetroGraphValidationService>()
    val contextA = index.contextsFor(graphA).single()
    val contextB = index.contextsFor(graphB).single()
    validationService.validate(fileA, contextA)

    // Same ClassId, different declarations: only the validated one has a result
    assertNotNull(validationService.cachedResult(fileA, contextA))
    assertNull(validationService.cachedResult(fileA, contextB))
  }

  fun testBinaryGraphSupertypeMembersMerge() {
    module.withMetroLibFixtureLibrary {
      val result =
        validate(
          """
          import libtest.LibBaseGraph

          @DependencyGraph
          interface AppGraph : LibBaseGraph
          """,
        )
      assertTrue(result.diagnostics.joinToString { it.render() }, result.diagnostics.isEmpty())
      assertTrue(result.topology!!.sortedKeys.any { it.renderedType == "libtest.LibJson" })
    }
  }

  fun testBinaryAssistedFactoryResolvesItsTransitiveDependencies() {
    module.withMetroLibFixtureLibrary {
      val result =
        validate(
          """
          import libtest.LibAssistedWidgetFactory

          @DependencyGraph(AppScope::class)
          interface AppGraph {
            val factory: LibAssistedWidgetFactory
          }
          """,
        )

      assertTrue(result.diagnostics.joinToString { it.render() }, result.diagnostics.isEmpty())
      assertTrue(result.bindings.any { key, _ -> key.renderedType == "libtest.LibClientWithDeps" })
      assertTrue(result.bindings.any { key, _ -> key.renderedType == "libtest.LibHttpClient" })
    }
  }

  fun testBinaryGenericAssistedFactoriesUseConcreteRequestedTypes() {
    module.withMetroLibFixtureLibrary {
      val result =
        validate(
          """
          import libtest.LibGenericAssistedExample
          import libtest.LibGenericAssistedDifferent
          import libtest.LibInheritedGenericAssistedFactory
          import libtest.LibWrappedGenericAssisted

          @DependencyGraph
          interface AppGraph {
            val first: LibGenericAssistedExample.Factory<Int>
            val second: LibGenericAssistedExample.Factory2
            val third: LibGenericAssistedDifferent.Factory<Int, String>
            val fourth: LibGenericAssistedDifferent.Factory2<String>
            val inherited: LibInheritedGenericAssistedFactory<Int>
            val wrapped: LibWrappedGenericAssisted.Factory<Int>

            @Provides fun provideInt(): Int = 1
            @Provides fun provideString(): String = "ready"
          }
          """,
        )

      assertTrue(result.diagnostics.joinToString { it.render() }, result.diagnostics.isEmpty())
      val factories = mutableListOf<KaBinding.AssistedFactory>()
      result.bindings.forEach { _, binding ->
        if (binding is KaBinding.AssistedFactory) factories += binding
      }
      assertEquals(6, factories.size)
      assertTrue(factories.none { it.targetTypeKey?.renderedType?.contains("<T") == true })
      assertTrue(result.bindings.any { key, _ -> key.renderedType == "kotlin.Int" })
      assertTrue(result.bindings.any { key, _ -> key.renderedType == "kotlin.String" })
    }
  }

  fun testBinaryGenericAssistedFactoryPreservesQualifiedDependencies() {
    module.withMetroLibFixtureLibrary {
      val result =
        validate(
          """
          import libtest.LibEndpoint
          import libtest.LibQualifiedGenericAssisted

          @DependencyGraph
          interface AppGraph {
            val factory: LibQualifiedGenericAssisted.Factory<Int>

            @Provides @LibEndpoint("primary") fun provideInt(): Int = 1
          }
          """,
        )

      assertTrue(result.diagnostics.joinToString { it.render() }, result.diagnostics.isEmpty())
      val factories = mutableListOf<KaBinding.AssistedFactory>()
      result.bindings.forEach { _, binding ->
        if (binding is KaBinding.AssistedFactory) factories += binding
      }
      assertNotNull(factories.single().targetConstructorDependencies.single().typeKey.qualifier)
    }
  }

  fun testBinaryGenericSuspendAssistedFactoryUsesConcreteDependency() {
    project.setMetroOptions("enable-suspend-providers" to "true")
    module.withMetroLibFixtureLibrary {
      val result =
        validate(
          """
          import libtest.LibSuspendGenericAssisted

          @DependencyGraph
          interface AppGraph {
            val factory: LibSuspendGenericAssisted.Factory<Int>

            @Provides suspend fun provideInt(): Int = 1
          }
          """,
        )

      assertTrue(result.diagnostics.joinToString { it.render() }, result.diagnostics.isEmpty())
      val factories = mutableListOf<KaBinding.AssistedFactory>()
      result.bindings.forEach { _, binding ->
        if (binding is KaBinding.AssistedFactory) factories += binding
      }
      val factory = factories.single()
      assertTrue(factory.factoryFunctionIsSuspend)
      assertEquals(
        "kotlin.Int",
        factory.targetConstructorDependencies.single().typeKey.renderedType,
      )
    }
  }

  fun testSourceGenericAssistedFactoryResolvesConsumerModuleBinaryDependencies() {
    module.withMetroLibFixtureLibrary {
      val result =
        validate(
          """
          import libtest.LibClientWithDeps

          @AssistedInject
          class Example<T>(@Assisted val id: String, val dependency: T) {
            @AssistedFactory
            fun interface Factory<T> {
              fun create(id: String): Example<T>
            }
          }

          @DependencyGraph(AppScope::class)
          interface AppGraph {
            val factory: Example.Factory<LibClientWithDeps>
          }
          """,
        )

      assertTrue(result.diagnostics.joinToString { it.render() }, result.diagnostics.isEmpty())
      assertTrue(result.bindings.any { key, _ -> key.renderedType == "libtest.LibClientWithDeps" })
      assertTrue(result.bindings.any { key, _ -> key.renderedType == "libtest.LibHttpClient" })
    }
  }

  fun testHintedBinaryContributionResolvesItsTransitiveDependencies() {
    module.withMetroLibFixtureLibrary {
      val result =
        validate(
          """
          import libtest.LibTransitiveService

          @DependencyGraph(AppScope::class)
          interface AppGraph {
            val service: LibTransitiveService
          }
          """,
        )

      assertTrue(result.diagnostics.joinToString { it.render() }, result.diagnostics.isEmpty())
      assertTrue(result.bindings.any { key, _ -> key.renderedType == "libtest.LibClientWithDeps" })
      assertTrue(result.bindings.any { key, _ -> key.renderedType == "libtest.LibHttpClient" })
    }
  }

  fun testCapturedValidationKeepsSourceNamesAndLocations() {
    val file =
      myFixture.configureMetroFile(
        """
      interface Missing
      @Inject class NeedsMissing(val missing: Missing)

      @DependencyGraph
      interface AppGraph {
        val value: NeedsMissing
      }
      """,
      )
    val index = refreshedIndex(file)
    val graph = index.graphs.single()
    val context = index.contextsFor(graph).single()
    val captured =
      ValidationInputCapture(project)
        .capture(file, context, includeExtensions = false)
        .inputs
        .last() as ValidationInput.Unsealed
    val binding = index.bindings.single { it is KaBinding.ConstructorInjected }
    val location = captured.sources.location(binding)
    assertNotNull(location)

    WriteCommandAction.runWriteCommandAction(project) {
      val document = myFixture.editor.document
      document.insertString(0, "\n\n")
      val nameStart = document.text.indexOf("val value:") + "val ".length
      document.replaceString(nameStart, nameStart + "value".length, "renamed")
      PsiDocumentManager.getInstance(project).commitAllDocuments()
    }

    val result =
      KaBindingGraph(captured.session, captured.queryContext, captured.options, captured.sources)
        .seal()
    val stack = result.diagnostics.single { it.id == MetroDiagnosticId.MISSING_BINDING }.stack
    assertTrue(stack.any { it.graphContext == "test.AppGraph.value" })
    assertTrue(stack.any { it.graphContext == location })

    val updatedIndex = refreshedIndex(file)
    val updatedGraph = updatedIndex.graphs.single()
    val updatedContext = updatedIndex.contextsFor(updatedGraph).single()
    val updated =
      project
        .service<MetroGraphValidationService>()
        .validate(file, updatedContext)
        .requireCompleted()
    val updatedStack =
      updated.diagnostics.single { it.id == MetroDiagnosticId.MISSING_BINDING }.stack
    assertTrue(updatedStack.any { it.graphContext == "test.AppGraph.renamed" })
    assertFalse(updatedStack.any { it.graphContext == location })
  }

  fun testCapturedDuplicateLocationsSurviveSourceEdits() {
    val file =
      myFixture.configureMetroFile(
        """
      @DependencyGraph
      interface AppGraph {
        val value: String
        @Provides fun first(): String = "first"
        @Provides fun second(): String = "second"
      }
      """,
      )
    val index = refreshedIndex(file)
    val context = index.contextsFor(index.graphs.single()).single()
    val captured =
      ValidationInputCapture(project)
        .capture(file, context, includeExtensions = false)
        .inputs
        .last() as ValidationInput.Unsealed
    val locations =
      index.bindings.filterIsInstance<KaBinding.Provided>().map { captured.sources.location(it)!! }
    assertEquals(2, locations.size)
    WriteCommandAction.runWriteCommandAction(project) {
      myFixture.editor.document.insertString(0, "\n\n\n")
      PsiDocumentManager.getInstance(project).commitAllDocuments()
    }

    val result =
      KaBindingGraph(captured.session, captured.queryContext, captured.options, captured.sources)
        .seal()
    val diagnostic =
      result.diagnostics.single { it.id == MetroDiagnosticId.DUPLICATE_BINDING }.render()
    for (location in locations) assertTrue(diagnostic, location in diagnostic)
  }

  fun testResultsAreCachedPerIndex() {
    val file =
      myFixture.configureMetroFile(
        """
        @DependencyGraph
        interface AppGraph
        """,
      )
    val index = project.service<MetroResolutionService>().awaitIndex(file)
    val graph = index.graphs.single()
    val context = index.contextsFor(graph).single()
    val validationService = project.service<MetroGraphValidationService>()
    val first = validationService.validate(file, context)
    val second = validationService.validate(file, context)
    assertSame(first, second)
  }

  fun testAsyncValidationAllowsWritesWhileSealingCapturedInputs() {
    val file =
      myFixture.configureMetroFile(
        """
      interface Missing
      @Inject class NeedsMissing(val missing: Missing)

      @DependencyGraph
      interface AppGraph {
        val value: NeedsMissing
      }
      """,
      )
    val index = refreshedIndex(file)
    val context = index.contextsFor(index.graphs.single()).single()
    val validationService = project.service<MetroGraphValidationService>()
    val ready = CompletableFuture<Unit>()
    val releaseSeal = CountDownLatch(1)
    val heldReadAccess = AtomicBoolean()
    val delivered = CompletableFuture<KaGraphValidationResult>()
    var job: Job? = null
    validationService.setBeforeGraphSealObserver {
      heldReadAccess.set(ApplicationManager.getApplication().isReadAccessAllowed)
      ready.complete(Unit)
      releaseSeal.await()
    }
    try {
      val started = validationService.validateAsync(file, context) { delivered.complete(it) }
      job = started
      started.invokeOnCompletion { failure ->
        if (failure != null) {
          ready.completeExceptionally(failure)
          delivered.completeExceptionally(failure)
        }
      }
      PlatformTestUtil.waitForFuture(ready, 30_000)
      // Check before taking write access so a regression fails without blocking the EDT.
      assertFalse(heldReadAccess.get())
      WriteCommandAction.runWriteCommandAction(project) {
        val document = myFixture.editor.document
        document.insertString(0, "\n\n")
        val nameStart = document.text.indexOf("val value:") + "val ".length
        document.replaceString(nameStart, nameStart + "value".length, "renamed")
        PsiDocumentManager.getInstance(project).commitAllDocuments()
      }
      releaseSeal.countDown()

      val result = PlatformTestUtil.waitForFuture(delivered, 30_000).requireCompleted()
      val stack = result.diagnostics.single { it.id == MetroDiagnosticId.MISSING_BINDING }.stack
      assertTrue(stack.any { it.graphContext == "test.AppGraph.value" })
      refreshedIndex(file)
      // Edits during a seal leave its result available with the generation's stale marker.
      assertTrue(validationService.cachedResult(file, context)!!.stale)
    } finally {
      releaseSeal.countDown()
      job?.cancel()
      validationService.setBeforeGraphSealObserver(null)
    }
  }

  fun testAsyncExtensionValidationUsesCapturedDiagnosticSources() {
    module.addKotlinStdlibLibrary()
    val file =
      myFixture.configureMetroFile(
        """
      @AssistedInject
      class Widget(@Assisted val id: String) {
        @AssistedFactory
        interface Factory {
          fun create(id: String): Widget
        }
      }

      @Inject class Consumer(val first: Lazy<Widget.Factory>, val second: Lazy<Widget.Factory>)

      @GraphExtension
      interface ChildGraph {
        val consumer: Consumer
      }

      @DependencyGraph
      interface AppGraph {
        val child: ChildGraph
        val text: String
        @Provides fun first(): String = "first"
        @Provides fun second(): String = "second"
      }
      """,
      )
    val index = refreshedIndex(file)
    val graph = index.graphs.single { it.name == "AppGraph" }
    val context = index.contextsFor(graph).single()
    val validationService = project.service<MetroGraphValidationService>()
    val heldReadAccess = AtomicBoolean()
    val seals = AtomicInteger()
    validationService.setBeforeGraphSealObserver {
      if (ApplicationManager.getApplication().isReadAccessAllowed) heldReadAccess.set(true)
      seals.incrementAndGet()
    }
    try {
      for (useContext in listOf(false, true)) {
        validationService.clearResults()
        val delivered = CompletableFuture<List<KaGraphValidationResult>>()
        val job =
          if (useContext) {
            validationService.validateWithExtensionsAsync(context) { delivered.complete(it) }
          } else {
            validationService.validateWithExtensionsAsync(graph) { delivered.complete(it) }
          }
        job.invokeOnCompletion { failure ->
          if (failure != null) delivered.completeExceptionally(failure)
        }
        try {
          val results =
            PlatformTestUtil.waitForFuture(delivered, 30_000).map { it.requireCompleted() }
          assertEquals(listOf("ChildGraph", "AppGraph"), results.map { it.graph.name })
          val invalidRequests =
            results.first().diagnostics.filter { it.id == MetroDiagnosticId.INVALID_BINDING }
          val parameterNames =
            invalidRequests
              .map { (it.stack.first().pointer?.element as? KtParameter)?.name }
              .toSet()
          assertEquals(setOf("first", "second"), parameterNames)
          val duplicate =
            results.last().diagnostics.single { it.id == MetroDiagnosticId.DUPLICATE_BINDING }
          assertTrue(duplicate.render(), "Test.kt:" in duplicate.render())
        } finally {
          job.cancel()
        }
      }
      assertEquals(4, seals.get())
      assertFalse(heldReadAccess.get())
    } finally {
      validationService.setBeforeGraphSealObserver(null)
    }
  }

  fun testAsyncValidationCancellationAfterCapturePreventsPublication() {
    val file = myFixture.configureMetroFile("@DependencyGraph interface AppGraph")
    val index = refreshedIndex(file)
    val context = index.contextsFor(index.graphs.single()).single()
    val validationService = project.service<MetroGraphValidationService>()
    val ready = CompletableFuture<Unit>()
    val releaseSeal = CountDownLatch(1)
    val completed = CompletableFuture<Unit>()
    val delivered = AtomicBoolean()
    var job: Job? = null
    validationService.setBeforeGraphSealObserver {
      ready.complete(Unit)
      releaseSeal.await()
    }
    try {
      val started = validationService.validateAsync(file, context) { delivered.set(true) }
      job = started
      started.invokeOnCompletion { failure ->
        if (failure != null) ready.completeExceptionally(failure)
        completed.complete(Unit)
      }
      PlatformTestUtil.waitForFuture(ready, 30_000)
      started.cancel()
      releaseSeal.countDown()
      PlatformTestUtil.waitForFuture(completed, 30_000)
      UIUtil.dispatchAllInvocationEvents()
      assertFalse(delivered.get())
      assertNull(validationService.cachedResult(file, context))
    } finally {
      releaseSeal.countDown()
      job?.cancel()
      validationService.setBeforeGraphSealObserver(null)
    }
  }

  fun testSupersededAsyncValidationDoesNotPublishOrDeliverItsResult() {
    val sink = recordValidationTrace { assertSupersededAsyncValidation() }
    assertEquals(
      listOf("completed", "superseded"),
      sink.results("validation").map { it.metadata.getValue("outcome") }.sorted(),
    )
    assertEquals(2, sink.results("validation.capture").size)
    assertEquals(2, sink.results("validation.publish").size)
    assertEquals(1, sink.closeCount)
  }

  /** Pauses a completed run while its replacement computes and publishes under the same capture. */
  private fun assertSupersededAsyncValidation() {
    val file = myFixture.configureMetroFile("@DependencyGraph interface AppGraph")
    val index = refreshedIndex(file)
    val context = index.contextsFor(index.graphs.single()).single()
    val validationService = project.service<MetroGraphValidationService>()
    val firstReady = CompletableFuture<Unit>()
    val releaseFirst = CountDownLatch(1)
    val publicationAttempts = AtomicInteger()
    val firstResult = CompletableFuture<KaGraphValidationResult>()
    val secondResult = CompletableFuture<KaGraphValidationResult>()
    var firstJob: Job? = null
    var secondJob: Job? = null

    validationService.setBeforeValidationPublicationObserver { _, _ ->
      if (publicationAttempts.incrementAndGet() == 1) {
        firstReady.complete(Unit)
        releaseFirst.await()
      }
    }
    try {
      val startedFirstJob =
        validationService.validateAsync(file, context) { firstResult.complete(it) }
      firstJob = startedFirstJob
      startedFirstJob.invokeOnCompletion { failure ->
        if (failure != null) firstReady.completeExceptionally(failure)
      }
      PlatformTestUtil.waitForFuture(firstReady, 30_000)

      val startedSecondJob =
        validationService.validateAsync(file, context) { secondResult.complete(it) }
      secondJob = startedSecondJob
      startedSecondJob.invokeOnCompletion { failure ->
        if (failure != null) secondResult.completeExceptionally(failure)
      }
      val published = PlatformTestUtil.waitForFuture(secondResult, 30_000)
      releaseFirst.countDown()

      val firstCompleted = CompletableFuture<Unit>()
      startedFirstJob.invokeOnCompletion { firstCompleted.complete(Unit) }
      val secondCompleted = CompletableFuture<Unit>()
      startedSecondJob.invokeOnCompletion { secondCompleted.complete(Unit) }
      PlatformTestUtil.waitForFuture(firstCompleted, 30_000)
      PlatformTestUtil.waitForFuture(secondCompleted, 30_000)
      UIUtil.dispatchAllInvocationEvents()

      assertEquals(2, publicationAttempts.get())
      assertFalse(firstResult.isDone)
      assertSame(published, validationService.cachedResult(file, context)!!.result)
    } finally {
      releaseFirst.countDown()
      firstJob?.cancel()
      secondJob?.cancel()
      validationService.setBeforeValidationPublicationObserver(null)
    }
  }

  fun testClearDuringAsyncValidationPreventsRetainingTheCompletedResult() {
    val file = myFixture.configureMetroFile("@DependencyGraph interface AppGraph")
    val index = refreshedIndex(file)
    val context = index.contextsFor(index.graphs.single()).single()
    val validationService = project.service<MetroGraphValidationService>()
    val publicationReady = CompletableFuture<Unit>()
    val releasePublication = CountDownLatch(1)
    val delivered = CompletableFuture<KaGraphValidationResult>()
    val publicationHeldReadAccess = AtomicBoolean()
    var job: Job? = null

    validationService.setBeforeValidationPublicationObserver { _, _ ->
      publicationHeldReadAccess.set(ApplicationManager.getApplication().isReadAccessAllowed)
      publicationReady.complete(Unit)
      releasePublication.await()
    }
    try {
      val startedJob = validationService.validateAsync(file, context) { delivered.complete(it) }
      job = startedJob
      PlatformTestUtil.waitForFuture(publicationReady, 30_000)
      validationService.clearResults()
      releasePublication.countDown()

      PlatformTestUtil.waitForFuture(delivered, 30_000)
      val completed = CompletableFuture<Unit>()
      startedJob.invokeOnCompletion { completed.complete(Unit) }
      PlatformTestUtil.waitForFuture(completed, 30_000)
      UIUtil.dispatchAllInvocationEvents()

      assertFalse(publicationHeldReadAccess.get())
      assertNull(validationService.cachedResult(file, context))
    } finally {
      releasePublication.countDown()
      job?.cancel()
      validationService.setBeforeValidationPublicationObserver(null)
    }
  }

  fun testReverseValidationCompletionKeepsTheNewerResult() {
    val file = myFixture.configureMetroFile("@DependencyGraph interface AppGraph")
    val index = refreshedIndex(file)
    val context = index.contextsFor(index.graphs.single()).single()
    val validationService = project.service<MetroGraphValidationService>()
    val publicationAttempts = AtomicInteger()
    val firstReady = CompletableFuture<Long>()
    val secondReady = CompletableFuture<Long>()
    val releaseFirst = CountDownLatch(1)
    val releaseSecond = CountDownLatch(1)
    val executor = Executors.newFixedThreadPool(2)

    validationService.setBeforeValidationPublicationObserver { _, runVersion ->
      when (publicationAttempts.incrementAndGet()) {
        1 -> {
          firstReady.complete(runVersion)
          releaseFirst.await()
        }
        2 -> {
          secondReady.complete(runVersion)
          releaseSecond.await()
        }
      }
    }
    try {
      fun validateInBackground(): CompletableFuture<KaGraphValidationResult> {
        return CompletableFuture.supplyAsync(
          {
            runBlocking {
              retryCancelledIndexBuild {
                ApplicationManager.getApplication().runReadAction<KaGraphValidationResult> {
                  validationService.validate(file, context)
                }
              }
            }
          },
          executor,
        )
      }

      val first = validateInBackground()
      first.whenComplete { _, failure ->
        if (failure != null) firstReady.completeExceptionally(failure)
      }
      val firstRunVersion = PlatformTestUtil.waitForFuture(firstReady, 30_000)
      val second = validateInBackground()
      second.whenComplete { _, failure ->
        if (failure != null) secondReady.completeExceptionally(failure)
      }
      val secondRunVersion = PlatformTestUtil.waitForFuture(secondReady, 30_000)
      assertTrue(firstRunVersion < secondRunVersion)

      releaseSecond.countDown()
      val secondResult = PlatformTestUtil.waitForFuture(second, 30_000)
      releaseFirst.countDown()
      val firstResult = PlatformTestUtil.waitForFuture(first, 30_000)

      assertNotSame(firstResult, secondResult)
      assertSame(secondResult, validationService.cachedResult(file, context)!!.result)
    } finally {
      releaseFirst.countDown()
      releaseSecond.countDown()
      executor.shutdownNow()
      validationService.setBeforeValidationPublicationObserver(null)
    }
  }

  fun testAsyncValidationProgressCoalescesAndStillDeliversRemoval() {
    val file =
      myFixture.configureMetroFile(
        """
        @GraphExtension
        interface ChildGraph

        @DependencyGraph
        interface AppGraph {
          val child: ChildGraph
        }
        """,
      )
    val index = refreshedIndex(file)
    val graph = index.graphs.single { it.name == "AppGraph" }
    val validationService = project.service<MetroGraphValidationService>()
    val snapshots = mutableListOf<List<GraphValidationProgress>>()
    val sawActive = AtomicBoolean()
    val terminal = CompletableFuture<Unit>()
    validationService.addValidationProgressListener(testRootDisposable) { progress ->
      snapshots += progress
      if (progress.isEmpty()) {
        if (sawActive.get()) terminal.complete(Unit)
      } else {
        sawActive.set(true)
      }
    }
    UIUtil.dispatchAllInvocationEvents()
    snapshots.clear()

    val publicationReady = CountDownLatch(1)
    val startupFailure = AtomicReference<Throwable?>()
    val releasePublication = CountDownLatch(1)
    val delivered = CompletableFuture<List<KaGraphValidationResult>>()
    var job: Job? = null
    validationService.setBeforeValidationPublicationObserver { _, _ ->
      publicationReady.countDown()
      releasePublication.await()
    }
    try {
      val startedJob =
        validationService.validateWithExtensionsAsync(graph) { delivered.complete(it) }
      job = startedJob
      startedJob.invokeOnCompletion { failure ->
        if (failure != null) startupFailure.set(failure)
        publicationReady.countDown()
      }
      assertTrue(publicationReady.await(30, TimeUnit.SECONDS))
      startupFailure.get()?.let { throw AssertionError(it) }
      UIUtil.dispatchAllInvocationEvents()

      assertEquals(1, snapshots.size)
      val active = snapshots.single().single()
      assertEquals(1, active.completed)
      assertEquals(2, active.total)

      releasePublication.countDown()
      PlatformTestUtil.waitForFuture(delivered, 30_000)
      PlatformTestUtil.waitForFuture(terminal, 30_000)
      val completed = CompletableFuture<Unit>()
      startedJob.invokeOnCompletion { completed.complete(Unit) }
      PlatformTestUtil.waitForFuture(completed, 30_000)
      UIUtil.dispatchAllInvocationEvents()

      // Finishing the child may publish another update before the removal reaches the EDT.
      assertEquals(1, snapshots.count { it.isEmpty() })
      assertTrue(snapshots.last().isEmpty())
    } finally {
      releasePublication.countDown()
      job?.cancel()
      validationService.setBeforeValidationPublicationObserver(null)
    }
  }

  fun testResultsSurviveIndexInvalidationAsStale() {
    val file =
      myFixture.configureMetroFile(
        """
        @DependencyGraph
        interface AppGraph
        """,
      )
    val index = refreshedIndex(file)
    val graph = index.graphs.single()
    val context = index.contextsFor(graph).single()
    val validationService = project.service<MetroGraphValidationService>()
    val result = validationService.validate(file, context)
    assertFalse(validationService.cachedResult(file, context)!!.stale)
    assertSame(result, validationService.retainedResults().single().result)
    assertFalse(validationService.retainedResults().single().stale)

    // A new binding invalidates the index while the previous validation stays visible as stale.
    val document = checkNotNull(PsiDocumentManager.getInstance(project).getDocument(file))
    WriteCommandAction.runWriteCommandAction(project) {
      document.insertString(document.textLength, "\n\n@Inject class AddedBinding")
    }
    PsiDocumentManager.getInstance(project).commitAllDocuments()
    assertTrue(validationService.retainedResults().single().stale)
    val cached = validationService.cachedResult(file, context)!!
    assertSame(result, cached.result)
    assertTrue(cached.stale)

    val rebuiltIndex = refreshedIndex(file)
    assertNotSame(index.generationToken, rebuiltIndex.generationToken)
    val rebuiltGraph = rebuiltIndex.graphs.single()
    val rebuiltContext = rebuiltIndex.contextsFor(rebuiltGraph).single()
    val rebuiltResult = validationService.validate(file, rebuiltContext)
    assertNotSame(result, rebuiltResult)
    assertSame(rebuiltResult, validationService.validate(file, rebuiltContext))
    val rebuiltCached = validationService.cachedResult(file, rebuiltContext)!!
    assertSame(rebuiltResult, rebuiltCached.result)
    assertFalse(rebuiltCached.stale)
    assertFalse(validationService.retainedResults().single().stale)
  }

  fun testResultListenersCoalescePublicationAndObserveClears() {
    val file = myFixture.configureMetroFile("@DependencyGraph interface AppGraph")
    val index = refreshedIndex(file)
    val context = index.contextsFor(index.graphs.single()).single()
    val validationService = project.service<MetroGraphValidationService>()
    UIUtil.dispatchAllInvocationEvents()
    val listenerLifetime = Disposer.newDisposable()
    var notifications = 0
    val retainedCounts = mutableListOf<Int>()
    validationService.addResultListener(listenerLifetime) {
      assertTrue(ApplicationManager.getApplication().isDispatchThread)
      notifications++
      retainedCounts += validationService.retainedResults().size
    }
    try {
      validationService.validate(file, context)
      validationService.validate(file, context)
      UIUtil.dispatchAllInvocationEvents()
      assertEquals(listOf(1), retainedCounts)

      validationService.clearResults()
      UIUtil.dispatchAllInvocationEvents()
      assertEquals(listOf(1, 0), retainedCounts)
    } finally {
      Disposer.dispose(listenerLifetime)
    }
    validationService.validate(file, context)
    UIUtil.dispatchAllInvocationEvents()
    assertEquals(2, notifications)
  }

  fun testValidationCancelsWhenRetainedGraphDisappears() {
    val file =
      myFixture.configureMetroFile(
        """
        @DependencyGraph
        interface AppGraph
        """,
      )
    val index = project.service<MetroResolutionService>().awaitIndex(file)
    val graph = index.graphs.single()
    val context = index.contextsFor(graph).single()
    val validationService = project.service<MetroGraphValidationService>()
    val result = validationService.validate(file, context)

    val document = checkNotNull(PsiDocumentManager.getInstance(project).getDocument(file))
    val graphNameOffset = document.text.indexOf("AppGraph")
    WriteCommandAction.runWriteCommandAction(project) {
      document.replaceString(
        graphNameOffset,
        graphNameOffset + "AppGraph".length,
        "RenamedGraph",
      )
    }
    PsiDocumentManager.getInstance(project).commitAllDocuments()

    project.service<MetroResolutionService>().awaitIndex(file)
    val cached = validationService.cachedResult(file, context)!!
    assertSame(result, cached.result)
    assertTrue(cached.stale)

    try {
      validationService.validate(file, context)
      fail("Expected stale graph context validation to be cancelled")
    } catch (e: CancellationException) {
      assertEquals("Metro graph context is no longer available", e.message)
    }

    try {
      validationService.validateWithExtensions(file, graph)
      fail("Expected stale graph declaration validation to be cancelled")
    } catch (e: CancellationException) {
      assertEquals("Metro graph declaration is no longer current", e.message)
    }
  }
}
