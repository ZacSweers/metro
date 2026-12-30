// Copyright (C) 2025 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.graph

import androidx.collection.ScatterMap
import com.google.common.truth.Truth.assertThat
import dev.zacsweers.metro.compiler.diagnostics.MetroDiagnostic
import dev.zacsweers.metro.compiler.diagnostics.MetroDiagnosticId
import dev.zacsweers.metro.compiler.tracing.TraceScope
import kotlin.test.assertFails
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertTrue
import org.junit.Test

class BindingGraphTest : TraceScope by TraceScope.noop() {

  @Test
  fun `required graph root replaces an optional root for the same key`() {
    val typeKey = StringTypeKey("Missing")
    val optional = StringContextualTypeKey.create(typeKey, hasDefault = true)
    val required = StringContextualTypeKey.create(typeKey)
    val optionalEntry = StringBindingStack.Entry(optional, usage = "optional")
    val requiredEntry = StringBindingStack.Entry(required, usage = "required")
    val roots = linkedMapOf<StringContextualTypeKey, StringBindingStack.Entry>()

    roots.putGraphRoot(optional, optionalEntry)
    roots.putGraphRoot(required, requiredEntry)

    assertThat(roots.keys.single()).isSameInstanceAs(required)
    assertThat(roots.values.single()).isSameInstanceAs(requiredEntry)
  }

  @Test
  fun `optional graph root does not replace a required root for the same key`() {
    val typeKey = StringTypeKey("Missing")
    val required = StringContextualTypeKey.create(typeKey)
    val optional = StringContextualTypeKey.create(typeKey, hasDefault = true)
    val requiredEntry = StringBindingStack.Entry(required, usage = "required")
    val optionalEntry = StringBindingStack.Entry(optional, usage = "optional")
    val roots = linkedMapOf<StringContextualTypeKey, StringBindingStack.Entry>()

    roots.putGraphRoot(required, requiredEntry)
    roots.putGraphRoot(optional, optionalEntry)

    assertThat(roots.keys.single()).isSameInstanceAs(required)
    assertThat(roots.values.single()).isSameInstanceAs(requiredEntry)
  }

  @Test
  fun `graph roots with matching optionality keep the latest source`() {
    val typeKey = StringTypeKey("Missing")
    val first = StringContextualTypeKey.create(typeKey)
    val second = StringContextualTypeKey.create(typeKey)
    val firstEntry = StringBindingStack.Entry(first, usage = "first")
    val secondEntry = StringBindingStack.Entry(second, usage = "second")
    val roots = linkedMapOf<StringContextualTypeKey, StringBindingStack.Entry>()

    roots.putGraphRoot(first, firstEntry)
    roots.putGraphRoot(second, secondEntry)

    assertThat(roots.keys.single()).isSameInstanceAs(first)
    assertThat(roots.values.single()).isSameInstanceAs(secondEntry)
  }

  @Test
  fun `distinct graph roots keep their own sources`() {
    val first = StringContextualTypeKey.create(StringTypeKey("First"))
    val second = StringContextualTypeKey.create(StringTypeKey("Second"))
    val firstEntry = StringBindingStack.Entry(first)
    val secondEntry = StringBindingStack.Entry(second)
    val roots = linkedMapOf<StringContextualTypeKey, StringBindingStack.Entry>()

    roots.putGraphRoot(first, firstEntry)
    roots.putGraphRoot(second, secondEntry)

    assertThat(roots).containsExactly(first, firstEntry, second, secondEntry).inOrder()
  }

  @Test
  fun `required dependencies survive optional misses in either order`() {
    val missingType = "Missing".typeKey
    val optional = StringContextualTypeKey.create(missingType, hasDefault = true)
    val required = missingType.contextualTypeKey
    // Class lookups can return transient absence without adding a graph node.
    val absent =
      object :
        BaseBinding<String, StringTypeKey, StringContextualTypeKey> by missingType.toBinding() {
        override val isTransient = true
      }

    for (dependencies in listOf(listOf(optional, required), listOf(required, optional))) {
      val validationRequests = mutableListOf<StringContextualTypeKey>()
      val graph =
        MutableBindingGraph<
          String,
          StringTypeKey,
          StringContextualTypeKey,
          BaseBinding<String, StringTypeKey, StringContextualTypeKey>,
          StringBindingStack.Entry,
          StringBindingStack,
        >(
          newBindingStack = { StringBindingStack("AppGraph") },
          newBindingStackEntry = { contextKey, _, _ ->
            validationRequests += contextKey
            StringBindingStack.Entry(contextKey)
          },
          computeBindings = { _, _, _ -> setOf(absent) },
        )
      graph.tryPut("Consumer".typeKey.toBinding(dependencies), StringBindingStack("AppGraph"))

      val failure =
        assertFailsWith<IllegalStateException> {
          val prepared =
            graph.prepareSeal(
              shrinkUnusedBindings = false,
              onPopulated = { validationRequests.clear() },
            )
          prepared.finish(prepared.analyze())
        }

      assertThat(failure).hasMessageThat().contains("[Metro/MissingBinding]")
      assertThat(validationRequests.single()).isSameInstanceAs(required)
    }
  }

  @Test
  fun `unreachable bindings keep the last required request saved during population`() {
    val graph =
      StringGraph(
        newBindingStack = { StringBindingStack("AppGraph") },
        newBindingStackEntry = { request, _, _ ->
          StringBindingStack.Entry(request, usage = "is requested as $request")
        },
      )
    val optional = StringContextualTypeKey.create("Missing".typeKey, hasDefault = true)
    graph.tryPut(
      "Unused"
        .typeKey
        .toBinding(
          "Missing".contextualTypeKey,
          "Lazy<Missing>".contextualTypeKey,
          optional,
        ),
    )

    val failure = assertFailsWith<IllegalStateException> { graph.prepareSeal() }

    assertThat(failure).hasMessageThat().contains("Missing is requested as Lazy<Missing>")
  }

  @Test
  fun `dependencies with defaults can all remain absent`() {
    val optional = StringContextualTypeKey.create("Missing".typeKey, hasDefault = true)
    val graph = newStringBindingGraph()
    graph.tryPut("Consumer".typeKey.toBinding(optional, optional))

    val prepared = graph.prepareSeal(shrinkUnusedBindings = false)
    val result = assertIs<GraphTopology<StringTypeKey>>(prepared.finish(prepared.analyze()))

    assertThat(result.sortedKeys).containsExactly("Consumer".typeKey)
  }

  @Test
  fun `new graph roots use one map write without a lookup`() {
    val key = StringContextualTypeKey.create(StringTypeKey("Root"))
    val entry = StringBindingStack.Entry(key)
    var writes = 0
    var reads = 0
    val roots =
      object : LinkedHashMap<StringContextualTypeKey, StringBindingStack.Entry>() {
        override fun put(
          key: StringContextualTypeKey,
          value: StringBindingStack.Entry,
        ): StringBindingStack.Entry? {
          writes++
          return super.put(key, value)
        }

        override fun get(key: StringContextualTypeKey): StringBindingStack.Entry? {
          reads++
          return super.get(key)
        }
      }

    roots.putGraphRoot(key, entry)

    assertThat(writes).isEqualTo(1)
    assertThat(reads).isEqualTo(0)
  }

  @Test
  fun `existing bindings notify root and shared dependency requests in either order`() {
    val first = "First".contextualTypeKey
    val second = "Second".contextualTypeKey
    val sharedRequest = "Shared".contextualTypeKey
    val sharedBinding = sharedRequest.typeKey.toBinding()
    val providers =
      listOf(first, second).associate { it.typeKey to it.typeKey.toBinding(sharedRequest) }

    for (providerOrder in listOf(listOf(first, second), listOf(second, first))) {
      val rootKey = "Root".contextualTypeKey
      val rootEntry = StringBindingStack.Entry(rootKey, usage = "root")
      // Root dependency order controls when the computed providers enter the traversal queue.
      val rootBinding = rootKey.typeKey.toBinding(providerOrder)
      val computed = mutableListOf<StringContextualTypeKey>()
      val createdEntries = mutableListOf<StringBindingStack.Entry>()
      val observed =
        mutableListOf<Triple<StringContextualTypeKey, StringBinding, StringBindingStack.Entry>>()
      val graph =
        MutableBindingGraph<
          String,
          StringTypeKey,
          StringContextualTypeKey,
          StringBinding,
          StringBindingStack.Entry,
          StringBindingStack,
        >(
          newBindingStack = { StringBindingStack("AppGraph") },
          newBindingStackEntry = { contextKey, callingBinding, _ ->
            StringBindingStack.Entry(contextKey, usage = callingBinding?.typeKey?.type).also {
              createdEntries += it
            }
          },
          computeBindings = { contextKey, _, _ ->
            computed += contextKey
            setOf(providers.getValue(contextKey.typeKey))
          },
          onExistingBinding = { contextKey, binding, entry ->
            observed += Triple(contextKey, binding, entry)
          },
        )
      graph.tryPut(rootBinding, StringBindingStack("AppGraph"))
      graph.tryPut(sharedBinding, StringBindingStack("AppGraph"))

      val prepared = graph.prepareSeal(roots = mapOf(rootKey to rootEntry))
      prepared.finish(prepared.analyze())

      assertThat(computed).containsExactlyElementsIn(providerOrder).inOrder()
      assertThat(observed).hasSize(3)
      val root = observed.first()
      assertThat(root.first).isSameInstanceAs(rootKey)
      assertThat(root.second).isSameInstanceAs(rootBinding)
      assertThat(root.third).isSameInstanceAs(rootEntry)
      val dependencies = observed.drop(1)
      assertThat(dependencies.map { it.third.usage })
        .containsExactlyElementsIn(providerOrder.map { it.typeKey.type })
        .inOrder()
      for ((request = first, binding = second, entry = third) in dependencies) {
        assertThat(request).isSameInstanceAs(sharedRequest)
        assertThat(binding).isSameInstanceAs(sharedBinding)
        assertThat(entry.contextKey).isSameInstanceAs(request)
        assertThat(createdEntries).contains(entry)
      }
      assertThat(createdEntries).hasSize(4)
    }
  }

  @Test
  fun `siblings keep their request sites and enqueue their shared binding once`() {
    val stack = StringBindingStack("AppGraph")
    val shared = "Shared".typeKey.toBinding()
    val consumers =
      List(32) { i ->
        val request = StringContextualTypeKey.create(shared.typeKey, hasDefault = i % 2 == 0)
        "Consumer$i".typeKey.toBinding(request)
      }
    val resolved = mutableListOf<StringBinding>()
    var checks = 0
    val graph =
      MutableBindingGraph(
        newBindingStack = { stack },
        newBindingStackEntry = { request: StringContextualTypeKey, _: StringBinding?, _ ->
          StringBindingStack.Entry(request)
        },
        computeBindings = { request, current, _ ->
          assertThat(request.typeKey in current).isFalse()
          setOf(shared)
        },
        onExistingBinding = { _, _, _ -> error("The shared leaf is still in the queue") },
        onDependencyResolved = { caller, request, binding ->
          assertThat(binding).isSameInstanceAs(shared)
          assertThat(request).isSameInstanceAs(checkNotNull(caller).dependencies.single())
          resolved += caller
          checks = 0
        },
      )

    for (consumer in consumers) {
      graph.tryPut(consumer, stack)
    }

    // Only the shared leaf should check cancellation on dequeue after the final sibling.
    val prepared =
      graph.prepareSeal(
        shrinkUnusedBindings = false,
        ensureActive = { checks++ },
        onPopulated = { assertThat(checks).isEqualTo(1) },
      )
    prepared.finish(prepared.analyze())

    assertThat(resolved).containsExactlyElementsIn(consumers)
    assertThat(graph[shared.typeKey]).isSameInstanceAs(shared)
  }

  @Test
  fun `a transient result leaves room for a real binding and its dependencies`() {
    val stack = StringBindingStack("AppGraph")
    val leaf = "Leaf".typeKey
    val optional = StringContextualTypeKey.create(leaf, hasDefault = true)
    val absent =
      object : BaseBinding<String, StringTypeKey, StringContextualTypeKey> by leaf.toBinding() {
        override val isTransient = true
      }
    val dep = "Dependency".typeKey.toBinding()
    val real = leaf.toBinding(dep.typeKey)
    val graph =
      MutableBindingGraph<
        String,
        StringTypeKey,
        StringContextualTypeKey,
        BaseBinding<String, StringTypeKey, StringContextualTypeKey>,
        StringBindingStack.Entry,
        StringBindingStack,
      >(
        newBindingStack = { stack },
        newBindingStackEntry = { request, _, _ -> StringBindingStack.Entry(request) },
        computeBindings = { request, _, _ ->
          when {
            request.hasDefault -> setOf(absent)
            request.typeKey == leaf -> setOf(real)
            else -> setOf(dep)
          }
        },
      )
    graph.tryPut("Consumer".typeKey.toBinding(optional, leaf.contextualTypeKey), stack)

    val prepared = graph.prepareSeal(shrinkUnusedBindings = false)
    prepared.finish(prepared.analyze())

    assertThat(graph[leaf]).isSameInstanceAs(real)
    assertThat(graph[dep.typeKey]).isSameInstanceAs(dep)
  }

  @Test
  fun `shared results keep each extra binding`() {
    val shared = "Leaf".contextualTypeKey
    var lookups = 0
    val graph = newStringBindingGraph { request, _, _ ->
      setOf(request.typeKey.toBinding(), "Extra${lookups++}".typeKey.toBinding())
    }
    graph.tryPut("Consumer".typeKey.toBinding(shared, shared))

    val prepared = graph.prepareSeal(shrinkUnusedBindings = false)
    val result = assertIs<GraphTopology<StringTypeKey>>(prepared.finish(prepared.analyze()))

    assertThat(result.sortedKeys).containsAtLeast("Extra0".typeKey, "Extra1".typeKey)
  }

  @Test
  fun `existing bindings need no lookups or stack entries when observation is disabled`() {
    val sharedRequest = "Shared".contextualTypeKey
    val rootKey = "Root".contextualTypeKey
    val rootEntry = StringBindingStack.Entry(rootKey)
    var computed = 0
    var createdEntries = 0
    val graph =
      MutableBindingGraph<
        String,
        StringTypeKey,
        StringContextualTypeKey,
        StringBinding,
        StringBindingStack.Entry,
        StringBindingStack,
      >(
        newBindingStack = { StringBindingStack("AppGraph") },
        newBindingStackEntry = { contextKey, _, _ ->
          createdEntries++
          StringBindingStack.Entry(contextKey)
        },
        computeBindings = { _, _, _ ->
          computed++
          emptySet()
        },
      )
    graph.tryPut(rootKey.typeKey.toBinding(sharedRequest), StringBindingStack("AppGraph"))
    graph.tryPut(sharedRequest.typeKey.toBinding(), StringBindingStack("AppGraph"))

    val prepared = graph.prepareSeal(roots = mapOf(rootKey to rootEntry))
    prepared.finish(prepared.analyze())

    assertThat(computed).isEqualTo(0)
    assertThat(createdEntries).isEqualTo(0)
  }

  @Test
  fun put() {
    val key = "key".typeKey
    val [graph] = buildGraph { binding("key") }

    assertTrue(key in graph)
  }

  @Test
  fun `duplicate insert reports both bindings and keeps the first`() {
    val key = StringTypeKey("Service")
    val first = StringBinding(key)
    val second = StringBinding(key, listOf("Dependency".contextualTypeKey))
    val stack = StringBindingStack("AppGraph")
    val duplicates = mutableListOf<List<StringBinding>>()
    val graph =
      MutableBindingGraph(
        newBindingStack = { stack },
        newBindingStackEntry = { contextKey, _, _ -> StringBindingStack.Entry(contextKey) },
        errorReporter =
          object : ErrorReporter<StringBinding, StringBindingStack> {
            override fun report(
              diagnostic: MetroDiagnostic,
              stack: StringBindingStack,
              relatedBindings: List<StringBinding>,
            ) {
              assertThat(diagnostic.id).isEqualTo(MetroDiagnosticId.DUPLICATE_BINDING)
              duplicates += relatedBindings
            }
          },
      )

    graph.tryPut(first, stack)
    graph.tryPut(second, stack)

    assertThat(duplicates.single()).containsExactly(first, second).inOrder()
    assertThat(graph[key]).isSameInstanceAs(first)
  }

  @Test
  fun `put throws if graph is sealed`() {
    val [graph] = buildGraph { binding("key") }

    val exception =
      assertFailsWith<IllegalStateException> { graph.tryPut("key".typeKey.toBinding()) }
    assertThat(exception).hasMessageThat().contains("Graph already sealed")
  }

  @Test
  fun `seal processes dependencies and marks graph as sealed`() {
    val a = "A".typeKey
    val b = "B".typeKey
    val [graph, result] = buildGraph { a dependsOn b }

    assertThat(result.sortedKeys).containsExactly(b, a).inOrder()
    assertThat(graph.sealed).isTrue()
  }

  @Test
  fun `prepared analysis uses captured bindings and defers callbacks until finish`() {
    val events = mutableListOf<String>()
    var allowBindingReads = true
    val graph = newStringBindingGraph()
    val a = "A".contextualTypeKey
    val b = "B".contextualTypeKey
    val kept = "Kept".contextualTypeKey
    for (binding in
      listOf(a.typeKey.toBinding(b), b.typeKey.toBinding("() -> A".contextualTypeKey))) {
      graph.tryPut(
        object : BaseBinding<String, StringTypeKey, StringContextualTypeKey> by binding {
          override val dependencies: List<StringContextualTypeKey>
            get() {
              check(allowBindingReads) { "Analysis read binding dependencies" }
              return binding.dependencies
            }

          override val isImplicitlyDeferrable: Boolean
            get() {
              check(allowBindingReads) { "Analysis read binding deferral" }
              return binding.isImplicitlyDeferrable
            }
        },
      )
    }
    graph.tryPut(kept.typeKey.toBinding())
    graph.tryPut("Unused".typeKey.toBinding())
    val prepared =
      graph.prepareSeal(
        roots = mapOf(a to StringBindingStack.Entry(a)),
        keep = mapOf(kept to StringBindingStack.Entry(kept)),
        onPopulated = { events += "populated" },
        onSortedCycle = { cycle ->
          events += "cycle"
          assertThat(cycle).containsExactly(a.typeKey, b.typeKey)
        },
        validateBindings = { _, _, _, adjacency ->
          events += "validated"
          assertThat(adjacency.forward.keys).containsExactly(a.typeKey, b.typeKey, kept.typeKey)
        },
      )
    assertThat(graph.sealed).isTrue()
    assertThat(events).containsExactly("populated")

    allowBindingReads = false
    val analysis = prepared.analyze()
    assertThat(events).containsExactly("populated")

    allowBindingReads = true
    val topology = assertIs<GraphTopology<StringTypeKey>>(prepared.finish(analysis))
    assertThat(events).containsExactly("populated", "cycle", "validated").inOrder()
    assertThat(topology.reachableKeys).containsExactly(a.typeKey, b.typeKey, kept.typeKey)
    assertThat(topology.deferredTypes).containsExactly(b.typeKey)
    assertThat(topology.sortedKeys).containsAtLeast(b.typeKey, a.typeKey).inOrder()
  }

  @Test
  fun `prepared hard cycles are classified and reported only during finish`() {
    var suspendChecks = 0
    val graph =
      MutableBindingGraph<
        String,
        StringTypeKey,
        StringContextualTypeKey,
        StringBinding,
        StringBindingStack.Entry,
        StringBindingStack,
      >(
        newBindingStack = { StringBindingStack("AppGraph") },
        newBindingStackEntry = { contextKey, _, _ -> StringBindingStack.Entry(contextKey) },
        findSuspendCycleKey = { _, _ ->
          suspendChecks++
          null
        },
      )
    graph.tryPut("A".typeKey.toBinding("B".typeKey), StringBindingStack("AppGraph"))
    graph.tryPut("B".typeKey.toBinding("A".typeKey), StringBindingStack("AppGraph"))
    val prepared = graph.prepareSeal(shrinkUnusedBindings = false)

    val analysis = prepared.analyze()
    assertThat(suspendChecks).isEqualTo(0)

    val failure = assertFailsWith<IllegalStateException> { prepared.finish(analysis) }
    assertThat(suspendChecks).isEqualTo(1)
    assertThat(failure).hasMessageThat().contains("[Metro/DependencyCycle]")
  }

  @Test
  fun `preparation reports missing bindings before analysis`() {
    val graph = newStringBindingGraph()
    graph.tryPut("Consumer".typeKey.toBinding("Missing".typeKey))

    val failure =
      assertFailsWith<IllegalStateException> {
        graph.prepareSeal(shrinkUnusedBindings = false)
      }

    assertThat(failure).hasMessageThat().contains("[Metro/MissingBinding]")
  }

  @Test
  fun `seal checks for cancellation`() {
    val graph = newStringBindingGraph()
    repeat(300) { index -> graph.tryPut("Binding$index".typeKey.toBinding()) }
    var checks = 0

    assertFailsWith<BindingGraphCancellationException> {
      val prepared =
        graph.prepareSeal(
          shrinkUnusedBindings = false,
          ensureActive = {
            if (++checks == 2) {
              throw BindingGraphCancellationException()
            }
          },
        )
      prepared.finish(prepared.analyze())
    }
    assertThat(checks).isEqualTo(2)
  }

  @Test
  fun `self dependencies are deferred for wrapped types`() {
    val a = "A".typeKey
    val b = "B".typeKey

    val [_, result] =
      buildGraph {
        a dependsOn "() -> A".contextualTypeKey
        b dependsOn "Lazy<B>".contextualTypeKey
      }

    assertThat(result.adjacency.forward.getValue(a)).containsExactly(a)
    assertThat(result.adjacency.forward.getValue(b)).containsExactly(b)
    assertThat(result.deferredTypes).containsExactly(a, b)
  }

  @Test
  fun `seal deferrableTypeDependencyGraph`() {
    val aProvider = "() -> A".typeKey
    val b = "B".typeKey

    val [_, result] = buildGraph { aProvider dependsOn b }

    assertThat(result.sortedKeys).containsExactly(b, aProvider).inOrder()

    assertThat(result.deferredTypes).isEmpty()
  }

  @Test
  fun `seal throws for strict dependency cycle`() {
    val a = "A".typeKey
    val b = "B".typeKey
    val aBinding = a.toBinding(b)
    val bBinding = b.toBinding(a)
    val bindingGraph = newStringBindingGraph()

    bindingGraph.tryPut(aBinding)
    bindingGraph.tryPut(bBinding)

    val exception =
      assertFailsWith<IllegalStateException> {
        val prepared = bindingGraph.prepareSeal(shrinkUnusedBindings = false)
        val _ = prepared.finish(prepared.analyze())
      }
    assertThat(exception)
      .hasMessageThat()
      .contains(
        """
        [Metro/DependencyCycle] Found a dependency cycle while processing AppGraph

          cycle:
              +-> B -> A --+
              +------------+

          trace (in AppGraph):
              B
              A
              B
              ...

          help: you can break the cycle by injecting a deferred type at one edge, e.g. `() -> B` or
                `Lazy<B>`. Only do this if you know what you're doing though!
          docs: https://zacsweers.github.io/metro/latest/diagnostics/#dependencycycle
        """
          .trimIndent(),
      )
  }

  @Test
  fun `a strict cycle between unused bindings is reported only on request`() {
    val root = "Root".contextualTypeKey
    val roots = mapOf(root to StringBindingStack.Entry(root))
    fun newGraph() =
      newStringBindingGraph().apply {
        tryPut(root.typeKey.toBinding())
        tryPut("A".typeKey.toBinding("B".typeKey))
        tryPut("B".typeKey.toBinding("A".typeKey))
      }

    val shrunk = newGraph().prepareSeal(roots = roots)
    val topology = assertIs<GraphTopology<StringTypeKey>>(shrunk.finish(shrunk.analyze()))
    assertThat(topology.sortedKeys).containsExactly(root.typeKey)

    val checked = newGraph().prepareSeal(roots = roots, reportUnusedCycles = true)
    val failure = assertFailsWith<IllegalStateException> { checked.finish(checked.analyze()) }
    assertThat(failure).hasMessageThat().contains("+-> B -> A --+")
  }

  @Test
  fun `a deferred cycle between unused bindings is accepted`() {
    val root = "Root".contextualTypeKey
    val graph = newStringBindingGraph()
    graph.tryPut(root.typeKey.toBinding())
    graph.tryPut("A".typeKey.toBinding("Lazy<B>".contextualTypeKey))
    graph.tryPut("B".typeKey.toBinding("A".typeKey))

    val prepared =
      graph.prepareSeal(
        roots = mapOf(root to StringBindingStack.Entry(root)),
        reportUnusedCycles = true,
      )
    val topology = assertIs<GraphTopology<StringTypeKey>>(prepared.finish(prepared.analyze()))

    assertThat(topology.sortedKeys).containsExactly(root.typeKey)
    assertThat(topology.deferredTypes).isEmpty()
  }

  @Test
  fun `preparation scans absent defaults once`() {
    for (count in listOf(64, 128)) {
      val dependencies = absentDefaults(count)
      val graph = newStringBindingGraph()
      graph.tryPut("Consumer".typeKey.toBinding(dependencies))

      graph.prepareSeal(onPopulated = { dependencies.reads = 0 })

      assertThat(dependencies.reads).isEqualTo(count)
    }
  }

  @Test
  fun `preparation checks cancellation while scanning absent defaults`() {
    val dependencies = absentDefaults(64)
    val graph = newStringBindingGraph()
    graph.tryPut("Consumer".typeKey.toBinding(dependencies))

    assertFailsWith<BindingGraphCancellationException> {
      graph.prepareSeal(
        onPopulated = { dependencies.reads = 0 },
        ensureActive = {
          if (graph.sealed && dependencies.reads == 8) {
            throw BindingGraphCancellationException()
          }
        },
      )
    }
  }

  /** Each omitted argument requests a distinct key. */
  private fun absentDefaults(count: Int): CountingDependencyList {
    val requests =
      List(count) { StringContextualTypeKey.create("Missing$it".typeKey, hasDefault = true) }
    return CountingDependencyList(requests)
  }

  @Test
  fun `preparation scans eager sources once`() {
    val targetKeys = List(64) { "Element$it".contextualTypeKey }
    val dependencies = CountingDependencyList(targetKeys)
    val graph = newStringBindingGraph()
    graph.tryPut("Aggregate".typeKey.toBinding(dependencies))
    for (target in targetKeys) {
      graph.tryPut(target.typeKey.toBinding("() -> Aggregate".contextualTypeKey))
    }

    val prepared =
      graph.prepareSeal(
        shrinkUnusedBindings = false,
        onPopulated = { dependencies.reads = 0 },
      )
    val result = assertIs<GraphTopology<StringTypeKey>>(prepared.finish(prepared.analyze()))

    assertThat(result.deferredTypes).containsExactlyElementsIn(targetKeys.map { it.typeKey })
    // Adjacency captures edge kinds in the same pass over the original dependencies.
    assertThat(dependencies.reads).isEqualTo(targetKeys.size)
  }

  @Test
  fun `preparation scans wrapped sources twice and analysis reads only the snapshot`() {
    val targets = List(64) { "Element$it".typeKey }
    val dependencies = CountingDependencyList(targets.map { "() -> ${it.type}".contextualTypeKey })
    val graph = newStringBindingGraph()
    graph.tryPut("Aggregate".typeKey.toBinding(dependencies))
    for (target in targets) {
      graph.tryPut(target.toBinding("Aggregate".typeKey))
    }
    val prepared =
      graph.prepareSeal(
        shrinkUnusedBindings = false,
        onPopulated = { dependencies.reads = 0 },
      )

    // Wrapped sources need a second pass to remove targets with eager parallel requests.
    assertThat(dependencies.reads).isEqualTo(targets.size * 2)
    dependencies.reads = 0
    val topology = assertIs<GraphTopology<StringTypeKey>>(prepared.finish(prepared.analyze()))

    assertThat(topology.deferredTypes).containsExactly("Aggregate".typeKey)
    assertThat(dependencies.reads).isEqualTo(0)
  }

  @Test
  fun `prepared analysis classifies high fan-out edges in linear work`() {
    fun analysisChecks(targetCount: Int): Int {
      val targetKeys = List(targetCount) { "Element$it".contextualTypeKey }
      val graph = newStringBindingGraph()
      graph.tryPut("Aggregate".typeKey.toBinding(targetKeys))
      for (target in targetKeys) {
        graph.tryPut(target.typeKey.toBinding("Return".typeKey))
      }
      graph.tryPut("Return".typeKey.toBinding("() -> Aggregate".contextualTypeKey))
      var analyzing = false
      var checks = 0
      val prepared =
        graph.prepareSeal(
          shrinkUnusedBindings = false,
          ensureActive = {
            if (analyzing) {
              checks++
            }
          },
        )

      analyzing = true
      val analysis = prepared.analyze()
      analyzing = false
      val topology = assertIs<GraphTopology<StringTypeKey>>(prepared.finish(analysis))
      assertThat(topology.deferredTypes).containsExactly("Return".typeKey)
      return checks
    }

    // A single deferred return edge keeps the cycle search linear as the source fan-out grows.
    val smaller = analysisChecks(128)
    val larger = analysisChecks(256)
    assertThat(larger).isLessThan(smaller * 3)
  }

  @Test
  fun `eager parallel requests keep cycles hard in either order`() {
    val eager = "B".contextualTypeKey
    val deferred = "() -> B".contextualTypeKey
    for (dependencies in listOf(listOf(eager, deferred), listOf(deferred, eager))) {
      val graph = newStringBindingGraph()
      graph.tryPut("A".typeKey.toBinding(dependencies))
      graph.tryPut("B".typeKey.toBinding("A".contextualTypeKey))

      val failure =
        assertFailsWith<IllegalStateException> {
          val prepared = graph.prepareSeal(shrinkUnusedBindings = false)
          prepared.finish(prepared.analyze())
        }

      assertThat(failure).hasMessageThat().contains("[Metro/DependencyCycle]")
    }
  }

  @Test
  fun `implicit deferral permits eager parallel requests in either order`() {
    val eager = "B".contextualTypeKey
    val deferred = "() -> B".contextualTypeKey
    for (dependencies in listOf(listOf(eager, deferred), listOf(deferred, eager))) {
      val graph = newStringBindingGraph()
      graph.tryPut("A".typeKey.toBinding(dependencies))
      graph.tryPut(
        StringBinding(
          "B".contextualTypeKey,
          listOf("A".contextualTypeKey),
          kind = WorkloadBindingKind.INSTANCE,
        ),
      )

      val prepared = graph.prepareSeal(shrinkUnusedBindings = false)
      val result = assertIs<GraphTopology<StringTypeKey>>(prepared.finish(prepared.analyze()))

      assertThat(result.deferredTypes).containsExactly("A".typeKey)
    }
  }

  @Test
  fun `prepared cycle analysis observes cancellation`() {
    val targetKeys = List(64) { "Element$it".contextualTypeKey }
    val dependencies = CountingDependencyList(targetKeys)
    val graph = newStringBindingGraph()
    graph.tryPut("Aggregate".typeKey.toBinding(dependencies))
    for (target in targetKeys) {
      graph.tryPut(target.typeKey.toBinding("() -> Aggregate".contextualTypeKey))
    }
    var analyzing = false
    var checks = 0
    val prepared =
      graph.prepareSeal(
        shrinkUnusedBindings = false,
        ensureActive = {
          if (analyzing && ++checks == 8) {
            throw BindingGraphCancellationException()
          }
        },
      )
    dependencies.reads = 0
    analyzing = true

    assertFailsWith<BindingGraphCancellationException> { prepared.analyze() }

    assertThat(checks).isEqualTo(8)
    assertThat(dependencies.reads).isEqualTo(0)
  }

  @Test
  fun `seal ignores soft cycles and reports only the hard cycle within a complex SCC`() {
    val a = "A".typeKey
    val b = "B".typeKey
    val c = "C".typeKey
    val d = "D".typeKey

    // SCC: {A, B, C, D}
    // Legal cycle: A -> B -> (() -> A)
    // Illegal cycle : D -> B -> C -> D

    val aBinding = a.toBinding(b.contextualTypeKey)
    val bBinding = b.toBinding("() -> A".contextualTypeKey, c.contextualTypeKey)
    val cBinding = c.toBinding(d.contextualTypeKey)
    val dBinding = d.toBinding(b.contextualTypeKey)

    val bindingGraph = newStringBindingGraph()
    bindingGraph.tryPut(aBinding)
    bindingGraph.tryPut(bBinding)
    bindingGraph.tryPut(cBinding)
    bindingGraph.tryPut(dBinding)

    val exception =
      assertFailsWith<IllegalStateException> {
        val prepared = bindingGraph.prepareSeal(shrinkUnusedBindings = false)
        val _ = prepared.finish(prepared.analyze())
      }

    val message = exception.message!!

    val cycleLine = message.lines().find { it.contains("+->") }?.trim() ?: ""

    // Must contain B, C, and D, not A
    assertThat(cycleLine).contains("B")
    assertThat(cycleLine).contains("C")
    assertThat(cycleLine).contains("D")
    assertThat(cycleLine).doesNotContain("A")

    // Verify Trace
    val traceSection = message.substringAfter("trace (in AppGraph):").substringBefore("help:")
    assertThat(traceSection).doesNotContain("A")
    assertThat(traceSection).contains("B")
    assertThat(traceSection).contains("C")
    assertThat(traceSection).contains("D")
  }

  @Test
  fun hardCycleSearchScalesWithSparseTailEdges() {
    val smaller = hardCycleAnalysisChecks(tailSize = 128, dense = false)
    val larger = hardCycleAnalysisChecks(tailSize = 256, dense = false)

    assertTrue(larger < smaller * 3, "Analysis checks grew from $smaller to $larger")
  }

  @Test
  fun hardCycleSearchScalesWithDenseTailEdges() {
    val smaller = hardCycleAnalysisChecks(tailSize = 128, dense = true)
    val larger = hardCycleAnalysisChecks(tailSize = 256, dense = true)

    // Doubling this tail adds about four times as many edges.
    assertTrue(larger < smaller * 6, "Analysis checks grew from $smaller to $larger")
  }

  /** Builds eager paths into a hard cycle and counts work during prepared analysis. */
  private fun hardCycleAnalysisChecks(tailSize: Int, dense: Boolean): Int {
    val graph = newStringBindingGraph()
    val first = "C0".typeKey
    val second = "C1".typeKey
    val tail = List(tailSize) { "Tail${it.toString().padStart(4, '0')}".typeKey }
    graph.tryPut(first.toBinding(second))
    // One deferred edge puts every tail vertex in the same component as the hard cycle.
    graph.tryPut(
      second.toBinding(first.contextualTypeKey, "() -> ${tail.last().type}".contextualTypeKey),
    )
    for ((index, key = value) in tail.withIndex()) {
      val dependencies =
        if (dense) {
          listOf(first) + tail.take(index)
        } else if (index == 0) {
          listOf(first)
        } else {
          listOf(tail[index - 1])
        }
      graph.tryPut(key.toBinding(dependencies.map { it.contextualTypeKey }))
    }

    var checks = 0
    val prepared = graph.prepareSeal(shrinkUnusedBindings = false, ensureActive = { checks++ })
    checks = 0
    val analysis = prepared.analyze()
    val analysisChecks = checks
    assertThat(analysis.hardCycle).containsExactly(first, second)
    val failure = assertFailsWith<IllegalStateException> { prepared.finish(analysis) }
    assertThat(failure).hasMessageThat().contains("[Metro/DependencyCycle]")
    return analysisChecks
  }

  @Test
  fun `a dependency sorts before its consumer`() {
    val a = "A".typeKey
    val b = "B".typeKey
    val aBinding = a.toBinding(b)
    val bBinding = b.toBinding()
    val bindingGraph = newStringBindingGraph()

    bindingGraph.tryPut(aBinding)
    bindingGraph.tryPut(bBinding)

    val result =
      assertIs<GraphTopology<StringTypeKey>>(bindingGraph.seal(shrinkUnusedBindings = false))
    assertThat(result.sortedKeys).containsExactly(b, a).inOrder()
  }

  @Test
  fun `transitive dependencies sort before their consumers`() {
    val a = "A".typeKey
    val b = "B".typeKey
    val c = "C".typeKey
    val aBinding = a.toBinding(b)
    val bBinding = b.toBinding(c)
    val bindingC = c.toBinding()
    val bindingGraph = newStringBindingGraph()

    bindingGraph.tryPut(aBinding)
    bindingGraph.tryPut(bBinding)
    bindingGraph.tryPut(bindingC)

    val result =
      assertIs<GraphTopology<StringTypeKey>>(bindingGraph.seal(shrinkUnusedBindings = false))
    assertThat(result.sortedKeys).containsExactly(c, b, a).inOrder()
  }

  @Test
  fun `medium length traversal`() {
    val [_, result] = buildChainedGraph("A", "B", "C", "D", "E")

    assertThat(result.sortedKeys.map { it.type }).containsExactly("E", "D", "C", "B", "A").inOrder()
  }

  @Test
  fun `seal handles constructor injected types with dependencies`() {
    val c = "C".typeKey
    val d = "D".typeKey
    val e = "E".typeKey
    val a = "A".typeKey
    val dBinding = d.toBinding()
    val eBinding = e.toBinding(d)
    val cBinding = c.toBinding(e)

    val [graph, result] =
      buildGraph {
        constructorInjected(dBinding)
        constructorInjected(eBinding)
        constructorInjected(cBinding)
        a dependsOn c
        c dependsOn e
        e dependsOn d
      }

    assertThat(result.sortedKeys).containsAtLeast(d, e, c).inOrder()
    with(graph) {
      assertThat(contains(c)).isTrue()
      assertThat(contains(d)).isTrue()
      assertThat(contains(e)).isTrue()
    }
  }

  @Test
  fun `short traversal with 3 nodes`() {
    // Create a short chain A1 -> A2 -> A3
    val [_, result] =
      buildGraph {
        "A1" dependsOn "A2"
        "A2" dependsOn "A3"
      }

    assertThat(result.sortedKeys.map { it.type }).containsExactly("A3", "A2", "A1").inOrder()
  }

  @Test
  fun `simple self cycle with Provider type`() {
    // A -> (() -> A)
    val [_, result] =
      buildGraph {
        // Create a direct cycle
        "A".dependsOn("() -> A")
      }

    assertThat(result.adjacency.forward.getValue("A".typeKey)).containsExactly("() -> A".typeKey)
    assertThat(result.deferredTypes).containsExactly("A".typeKey)
  }

  @Test
  fun `mix of computed and non-computed bindings`() {
    // Create a graph with both computed and non-computed bindings
    val computedTypes = setOf("Computed1", "Computed2", "Computed3")

    val [graph, result] =
      buildGraph {
        // Add some regular bindings
        val a = binding("A")
        val b = binding("B")
        val c = binding("C")

        // Create dependencies on computed bindings
        a dependsOn "Computed1"
        b dependsOn "Computed2"
        c dependsOn "Computed3"

        // Create dependencies between computed bindings
        "Computed1".typeKey dependsOn "Computed2"
        "Computed2".typeKey dependsOn "Computed3"
      }

    // Verify that all bindings are in the graph
    with(graph) {
      assertThat(contains("A".typeKey)).isTrue()
      assertThat(contains("B".typeKey)).isTrue()
      assertThat(contains("C".typeKey)).isTrue()

      // Verify computed bindings are in the graph
      for (type in computedTypes) {
        assertThat(contains(type.typeKey)).isTrue()
      }
    }

    // Each accessor must follow all of its computed dependencies.
    val order = result.sortedKeys.map { it.type }
    assertThat(order).containsAtLeast("Computed3", "Computed2", "Computed1", "A").inOrder()
    assertThat(order).containsAtLeast("Computed3", "Computed2", "B").inOrder()
    assertThat(order).containsAtLeast("Computed3", "C").inOrder()
  }

  @Test
  fun `direct cycle with lazy`() {
    // A -> Lazy<A>
    val [_, result] = buildGraph { "A" dependsOn "Lazy<A>" }

    assertThat(result.adjacency.forward.getValue("A".typeKey)).containsExactly("Lazy<A>".typeKey)
    assertThat(result.deferredTypes).containsExactly("A".typeKey)
  }

  @Test
  fun `duplicate bindings are an error - same key - equal bindings`() {
    val throwable = assertFails {
      buildGraph {
        binding("A")
        binding("A")
      }
    }
    assertThat(throwable)
      .hasMessageThat()
      .contains(
        """
        [Metro/DuplicateBinding] Multiple bindings found for A

              A
              A

          note: the duplicate bindings are all equal
          help: remove or disambiguate the duplicate bindings (e.g. with distinct qualifiers), or use
                @IntoSet/@IntoMap if you intended a multibinding
          docs: https://zacsweers.github.io/metro/latest/diagnostics/#duplicatebinding
        """
          .trimIndent(),
      )
  }

  @Test
  fun `duplicate bindings are an error - same key - same bindings`() {
    val aBinding = "A".typeKey.toBinding()
    val throwable = assertFails {
      buildGraph {
        tryPut(aBinding)
        tryPut(aBinding)
      }
    }
    assertThat(throwable)
      .hasMessageThat()
      .contains(
        """
        [Metro/DuplicateBinding] Multiple bindings found for A

              A
              A

          note: the duplicate bindings are all the same instance
          help: remove or disambiguate the duplicate bindings (e.g. with distinct qualifiers), or use
                @IntoSet/@IntoMap if you intended a multibinding
          docs: https://zacsweers.github.io/metro/latest/diagnostics/#duplicatebinding
        """
          .trimIndent(),
      )
  }
}

private class BindingGraphCancellationException : RuntimeException()

/** Counts element reads so graph tests can bound dependency scans. */
private class CountingDependencyList(private val dependencies: List<StringContextualTypeKey>) :
  AbstractList<StringContextualTypeKey>() {
  var reads = 0

  override val size: Int
    get() = dependencies.size

  override fun get(index: Int): StringContextualTypeKey {
    reads++
    return dependencies[index]
  }
}

private val String.typeKey: StringTypeKey
  get() = contextualTypeKey.typeKey

private val String.contextualTypeKey: StringContextualTypeKey
  get() = StringTypeKey(this).contextualTypeKey

private val StringTypeKey.contextualTypeKey: StringContextualTypeKey
  get() = StringContextualTypeKey.create(this)

private fun StringTypeKey.toBinding(
  dependencies: List<StringContextualTypeKey> = emptyList(),
): StringBinding {
  return StringBinding(this, dependencies)
}

private fun StringTypeKey.toBinding(vararg dependencies: StringContextualTypeKey): StringBinding {
  return toBinding(dependencies.toList())
}

private fun StringTypeKey.toBinding(vararg dependencies: StringTypeKey): StringBinding {
  return toBinding(dependencies.map { it.contextualTypeKey })
}

private fun newStringBindingGraph(
  graph: String = "AppGraph",
  computeBinding:
    (StringContextualTypeKey, ScatterMap<StringTypeKey, *>, StringBindingStack) -> Set<
        StringBinding,
      > =
    { _, _, _ ->
      emptySet()
    },
): StringGraph {
  return StringGraph(
    newBindingStack = { StringBindingStack(graph) },
    newBindingStackEntry = { contextKey, _, _ -> StringBindingStack.Entry(contextKey) },
    computeBinding = computeBinding,
  )
}

@IgnorableReturnValue
context(traceScope: TraceScope)
private fun buildGraph(
  body: StringGraphBuilder.() -> Unit,
): Pair<StringGraph, GraphTopology<StringTypeKey>> {
  return StringGraphBuilder().apply(body).sealAndReturn()
}

// Helper method to create a graph with a chain of dependencies
context(traceScope: TraceScope)
private fun buildChainedGraph(
  vararg nodes: String,
): Pair<StringGraph, GraphTopology<StringTypeKey>> {
  return buildGraph {
    for (i in 0 until nodes.size - 1) {
      nodes[i] dependsOn nodes[i + 1]
    }
  }
}

internal class StringGraphBuilder {
  private val constructorInjectedTypes = mutableMapOf<StringTypeKey, StringBinding>()
  private val graph = newStringBindingGraph { contextKey, _, _ ->
    setOfNotNull(constructorInjectedTypes[contextKey.typeKey])
  }

  @IgnorableReturnValue
  fun binding(key: String): String {
    binding(key.contextualTypeKey)
    return key
  }

  @IgnorableReturnValue
  fun binding(contextKey: StringContextualTypeKey): StringContextualTypeKey {
    tryPut(contextKey.typeKey.toBinding())
    return contextKey
  }

  fun tryPut(binding: StringBinding) {
    graph.tryPut(binding)
  }

  @IgnorableReturnValue
  infix fun String.dependsOn(other: String): String {
    typeKey.dependsOn(other.contextualTypeKey)
    return other
  }

  @IgnorableReturnValue
  infix fun StringTypeKey.dependsOn(other: String): String {
    dependsOn(other.contextualTypeKey)
    return other
  }

  @IgnorableReturnValue
  infix fun StringTypeKey.dependsOn(other: StringTypeKey): StringTypeKey {
    dependsOn(other.contextualTypeKey)
    return other
  }

  @IgnorableReturnValue
  infix fun StringTypeKey.dependsOn(other: StringContextualTypeKey): StringContextualTypeKey {
    val currentDeps = graph[this]?.dependencies.orEmpty()
    val newBinding = StringBinding(this, currentDeps + other)
    graph.replace(newBinding)
    if (other.typeKey !in graph && other.typeKey !in constructorInjectedTypes) {
      graph.tryPut(other.typeKey.toBinding())
    }
    return other
  }

  @IgnorableReturnValue
  infix fun StringBinding.dependsOn(other: StringContextualTypeKey): StringContextualTypeKey {
    val currentDeps = dependencies
    graph.tryPut(typeKey.toBinding(currentDeps + other))
    if (other.typeKey !in graph) {
      graph.tryPut(other.typeKey.toBinding())
    }
    return other
  }

  fun constructorInjected(key: StringTypeKey) {
    constructorInjected(key.toBinding())
  }

  fun constructorInjected(binding: StringBinding) {
    constructorInjectedTypes[binding.typeKey] = binding
  }

  context(traceScope: TraceScope)
  fun sealAndReturn(): Pair<StringGraph, GraphTopology<StringTypeKey>> {
    val result = graph.seal(shrinkUnusedBindings = false)
    return graph to assertIs<GraphTopology<StringTypeKey>>(result)
  }
}
