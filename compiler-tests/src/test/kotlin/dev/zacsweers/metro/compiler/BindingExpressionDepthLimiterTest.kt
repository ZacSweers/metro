// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler

import kotlin.test.Test

/** Verifies that depth-limiting getters preserve binding behavior. */
class BindingExpressionDepthLimiterTest : DynamicJvmBoxTest() {

  @Test
  fun scalarGettersPreserveUnscopedBindings() {
    runDepthLimitingTest(testName = "ScalarDepthLimitingGetter", providerRoot = false)
  }

  @Test
  fun chainBelowDefaultDepthStaysInline() {
    runDepthLimitingTest(
      testName = "InlineBindingChain",
      providerRoot = false,
      bindingCount = 40,
      expectIntermediateGetter = false,
    )
  }

  @Test
  fun explicitFactorAddsGetterBelowDefaultDepth() {
    runDepthLimitingTest(
      testName = "ScaledDepthLimitingGetter",
      providerRoot = false,
      bindingCount = 40,
      factor = 0.5f,
      expectIntermediateGetter = true,
    )
  }

  @Test
  fun providerGettersPreserveLazinessAndUnscopedBindings() {
    runDepthLimitingTest(testName = "ProviderDepthLimitingGetter", providerRoot = true)
  }

  @Test
  fun suspendGettersPreserveUnscopedBindings() {
    runDepthLimitingTest(
      testName = "SuspendDepthLimitingGetter",
      providerRoot = false,
      usesSuspendBindings = true,
    )
  }

  @Test
  fun directFieldReadsStayInline() {
    checkPropertyReads(scoped = false)
  }

  @Test
  fun readingScopedValuesIncludesProviderCalls() {
    checkPropertyReads(scoped = true)
  }

  /** These trees differ only in how the graph gets the shared value. */
  private fun checkPropertyReads(scoped: Boolean) {
    runDynamicBoxTest("PropertyReads") {
      appendLine("@Scope annotation class GraphScope")

      if (scoped) {
        appendLine("@SingleIn(GraphScope::class) @Inject class Value")
      } else {
        appendLine("class Value")
      }

      // Four branches cost 105 units with field reads and 205 with provider calls.
      val inputs = List(24) { "p$it: Value" }.joinToString()
      appendLine("@Inject class Branch<T>(val shared: Value, $inputs)")
      appendLine(
        "@Inject class Root(val a: Branch<Int>, b: Branch<String>, c: Branch<Long>, val d: Branch<Boolean>)",
      )
      appendLine("@DependencyGraph(GraphScope::class) interface Graph {")
      appendLine("  val root: Root")
      if (!scoped) {
        appendLine(
          "  @DependencyGraph.Factory interface Factory { fun create(@Provides value: Value): Graph }",
        )
      }

      appendLine("}")
      appendLine("fun box(): String {")
      if (scoped) {
        appendLine("  val graph = createGraph<Graph>()")
      } else {
        appendLine("  val graph = createGraphFactory<Graph.Factory>().create(Value())")
      }

      appendLine(
        "  val split = graph.javaClass.declaredMethods.any { it.returnType == Branch::class.java }",
      )
      appendLine("  assertEquals($scoped, split)")
      appendLine("  check(graph.root.a.shared === graph.root.d.shared)")
      appendLine("  return \"OK\"")
      appendLine("}")
    }
  }

  @Test
  fun shallowTreeCountsEveryConstructorArgument() {
    runDynamicBoxTest("RepeatedArguments") {
      appendWideBranches(arity = 52)
      appendLine(
        """
        class Root(val a: Branch<A>, val b: Branch<B>, val c: Branch<C>, val d: Service)

        @DependencyGraph interface Graph {
          val root: Root

          @Binds val Branch<D>.asService: Service

          @Provides fun provideRoot(a: Branch<A>, b: Branch<B>, c: Branch<C>, d: Service): Root =
            Root(a, b, c, d)
        }

        fun box(): String {
          val graph = createGraph<Graph>()
          val impl = graph.javaClass

          // Guard JVM method size before R8. At quarter scale, 1 KiB leaves room for
          // compiler changes while catching the unsplit tree in the root or any helper.
          val path = impl.name.replace('.', '/') + ".class"
          val bytes = checkNotNull(impl.classLoader.getResourceAsStream(path)).use { it.readBytes() }
          val methods = java.lang.classfile.ClassFile.of().parse(bytes).methods()

          // Abstract bridges have no Code attribute.
          val code = java.lang.classfile.Attributes.code()
          val largest = methods.mapNotNull { it.findAttribute(code).orElse(null)?.codeLength() }.max()
          check(largest <= 1024) { "Largest JVM method before R8 was " + largest + " bytes" }

          // Each 53-unit branch exceeds the scaled JVM budget of 28.
          val getters = impl.declaredMethods.filter { it.returnType == Branch::class.java }
          assertEquals(4, getters.size)
          check(getters.all { java.lang.reflect.Modifier.isPrivate(it.modifiers) })
          check(created == 0)
          val first = graph.root
          val second = graph.root
          check(first !== second)
          assertEquals(listOf(52, 104, 156, 208), listOf(first.a.end, first.b.end, first.c.end, first.d.end))
          assertEquals(416, second.d.end)
          return "OK"
        }
        """
          .trimIndent(),
      )
    }
  }

  @Test
  fun defaultLimitKeepsAnOrdinaryGetterIntact() {
    // Four 27-unit branches plus the root and three leaves cost exactly 112 units.
    checkInlineTree(arity = 26, extraLeaves = 3, expectedGetters = 0)
  }

  @Test
  fun defaultLimitSplitsOneUnitOverTheBudget() {
    checkInlineTree(arity = 26, extraLeaves = 4, expectedGetters = 1)
  }

  @Test
  fun branchesAtAQuarterOfTheLimitUseTheRemainingSpace() {
    // Each branch adds 28 units after its reserved read. Only the last one overflows.
    checkInlineTree(arity = 28, extraLeaves = 0, expectedGetters = 1)
  }

  @Test
  fun largeSiblingsSplitTogetherWhenTheCallOverflows() {
    // Each branch adds 29 units after its reserved read, above the 28-unit threshold.
    checkInlineTree(arity = 29, extraLeaves = 0, expectedGetters = 4)
  }

  @Test
  fun explicitLimitKeepsALargeGetterIntact() {
    checkInlineTree(arity = 190, extraLeaves = 3, expectedGetters = 0, inlineLimit = 768)
  }

  @Test
  fun explicitSizeKeepsAnExpressionAtTheLimitInline() {
    checkInlineTree(arity = 3, extraLeaves = 0, expectedGetters = 0, inlineLimit = 17)
  }

  @Test
  fun explicitSizeSplitsAnExpressionOneUnitOverTheLimit() {
    checkInlineTree(arity = 3, extraLeaves = 0, expectedGetters = 1, inlineLimit = 16)
  }

  /** Repeated leaves cost one unit per argument even though they share a binding key. */
  private fun checkInlineTree(
    arity: Int,
    extraLeaves: Int,
    expectedGetters: Int,
    inlineLimit: Int? = null,
  ) {
    runDynamicBoxTest("InlineTree") {
      appendInlineLimit(inlineLimit)
      appendWideBranches(arity = arity, chunkingFactor = 1f)
      val leaves = List(extraLeaves) { "leaf$it: Leaf" }.joinToString()
      val perRead = 4 * arity + extraLeaves
      appendLine(
        """
        @Inject class Root(a: Branch<A>, b: Branch<B>, c: Branch<C>, d: Branch<D>, $leaves)
        @DependencyGraph interface Graph { val root: Root }

        fun box(): String {
          val graph = createGraph<Graph>()
          val methods = graph.javaClass.declaredMethods
          assertEquals($expectedGetters, methods.count { it.returnType == Branch::class.java })
          graph.root
          assertEquals($perRead, created)
          graph.root
          assertEquals(${2 * perRead}, created)
          return "OK"
        }
        """
          .trimIndent(),
      )
    }
  }

  @Test
  fun partitionedDependencyLimitsItsCallerThroughAnAlias() {
    // Body extracts all eight branches. The root would fit in 106 units with the tail inline.
    checkPartitionedCaller(arity = 95, branches = 8)
  }

  @Test
  fun partitionedCallersLeaveRoomForConstructorArguments() {
    // One 110-unit branch plus six other arguments exceeds 112. All seven need getters.
    checkPartitionedCaller(arity = 109, branches = 7)
  }

  /** Service forwards Body's size and getter information to the root before it sizes the tail. */
  private fun checkPartitionedCaller(arity: Int, branches: Int) {
    runDynamicBoxTest("PartitionedCaller") {
      appendWideBranches(arity = arity, chunkingFactor = 1f)
      repeat(branches) { appendLine("class Key$it") }
      val inputs = List(branches) { "p$it: Branch<Key$it>" }.joinToString()
      val bodyLeaves = arity * branches
      val total = bodyLeaves + arity
      appendLine(
        """
        @Inject class Body($inputs) : Service { override val end = created }
        @Inject class Root(val body: Service, val tail: Branch<String>) {
          companion object { val atInit = created }
        }
        @DependencyGraph interface Graph {
          @Binds val Body.asService: Service
          val root: Root
        }

        fun box(): String {
          val graph = createGraph<Graph>()
          val getters = graph.javaClass.declaredMethods.count { it.returnType == Branch::class.java }
          assertEquals(${branches + 1}, getters)
          val first = graph.root
          assertEquals(0, Root.atInit)
          assertEquals($bodyLeaves, first.body.end)
          assertEquals($total, first.tail.end)
          assertEquals(${2 * total}, graph.root.tail.end)
          return "OK"
        }
        """
          .trimIndent(),
      )
    }
  }

  /** Omit the directive when the fixture exercises the platform default. */
  private fun StringBuilder.appendInlineLimit(limit: Int?) {
    if (limit != null) {
      appendLine("// MAX_INLINE_BINDING_SIZE: $limit")
    }
  }

  /** Generic specializations give each branch a distinct key with the same argument list. */
  private fun StringBuilder.appendWideBranches(
    arity: Int,
    chunkingFactor: Float = 0.25f,
  ) {
    appendLine("// FUNCTION_CHUNKING_FACTOR: $chunkingFactor")
    appendLine("private var created = 0")

    appendLine("@Inject class Leaf { init { created++ } }")
    val parameters = List(arity) { "p$it: Leaf" }
    appendLine("interface Service { val end: Int }")
    appendLine(
      "@Inject class Branch<T>(${parameters.joinToString()}) : Service { override val end = created }",
    )

    for (name in listOf("A", "B", "C", "D")) {
      appendLine("class $name")
    }
  }

  /** Runs a small generated graph through the full compiler and executes its box function. */
  private fun runDepthLimitingTest(
    testName: String,
    providerRoot: Boolean,
    usesSuspendBindings: Boolean = false,
    bindingCount: Int = 80,
    factor: Float? = null,
    expectIntermediateGetter: Boolean = true,
  ) {
    runDynamicBoxTest(testName) {
      if (factor != null) {
        appendLine("// FUNCTION_CHUNKING_FACTOR: $factor")
      }

      if (usesSuspendBindings) {
        appendLine("// ENABLE_SUSPEND_PROVIDERS")
        appendLine("// WITH_COROUTINES")
      }

      appendLine("private var created = 0")
      appendLine()

      // The default chain exceeds the inline depth limit without slowing normal tests.
      appendInjectedBindingChain(
        bindingCount = bindingCount,
        leafDependency = if (usesSuspendBindings) "String" else null,
        rootBody = "{ init { created++ } }",
      )

      appendLine()
      appendLine("@DependencyGraph")
      appendLine("interface DepthLimitedGraph {")
      if (usesSuspendBindings) {
        appendLine("  @Provides suspend fun provideValue(): String = \"value\"")
        appendLine("  suspend fun root(): Node0000")
      } else if (providerRoot) {
        appendLine("  val root: () -> Node0000")
      } else {
        appendLine("  val root: Node0000")
      }
      appendLine("}")
      appendLine()
      appendLine("fun box(): String {")
      appendLine("  val graph = createGraph<DepthLimitedGraph>()")

      if (!providerRoot && !usesSuspendBindings) {
        appendLine("  val hasIntermediateGetter = graph.javaClass.declaredMethods.any {")
        appendLine("    val type = it.returnType")
        appendLine("    type != Node0000::class.java && type.simpleName.startsWith(\"Node\")")
        appendLine("  }")
        appendLine("  assertEquals($expectIntermediateGetter, hasIntermediateGetter)")
      }

      appendLine("  check(created == 0)")
      if (usesSuspendBindings) {
        appendLine("  val first = runBlocking { graph.root() }")
        appendLine("  check(created == 1)")
        appendLine("  val second = runBlocking { graph.root() }")
      } else if (providerRoot) {
        appendLine("  val provider = graph.root")
        appendLine("  check(created == 0)")
        appendLine("  val first = provider()")
        appendLine("  check(created == 1)")
        appendLine("  val second = provider()")
      } else {
        appendLine("  val first = graph.root")
        appendLine("  check(created == 1)")
        appendLine("  val second = graph.root")
      }
      appendLine("  check(created == 2)")
      appendLine("  check(first !== second)")
      appendLine("  return \"OK\"")
      appendLine("}")
    }
  }
}
