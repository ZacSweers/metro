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
      appendLine("// FUNCTION_CHUNKING_FACTOR: 0.25")
      appendLine("@Scope annotation class GraphScope")

      if (scoped) {
        appendLine("@SingleIn(GraphScope::class) @Inject class Value")
      } else {
        appendLine("class Value")
      }

      val inputs = List(32) { "p$it: Value" }.joinToString()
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
  fun switchedMethodsCountProviderReadsThroughAliases() {
    runDynamicBoxTest("SwitchedReads") {
      appendLine("// FUNCTION_CHUNKING_FACTOR: 0.25")
      appendLine("// ENABLE_SWITCHING_PROVIDERS: true")
      appendLine("interface Value")
      appendLine("@SingleIn(AppScope::class) @Inject class Scoped : Value")
      appendLine("class Branch<T>(val first: Value)")
      appendLine("@DependencyGraph(AppScope::class) interface Graph {")
      appendLine("  @Binds val Scoped.asValue: Value")

      // Four calls fit the switch. Their scalar arguments each invoke a provider.
      val inputs = List(32) { "p$it: Value" }.joinToString()
      for (type in listOf("Int", "String", "Long", "Boolean")) {
        appendLine("  val branch$type: Provider<Branch<$type>>")
        appendLine("  @Provides fun make$type($inputs): Branch<$type> = Branch(p0)")
      }

      appendLine(
        """
        }

        fun box(): String {
          val graph = createGraph<Graph>()
          val first = graph.branchInt
          check(first.javaClass.declaredMethods.count { it.name.startsWith("invoke") } > 1)
          check(first() !== first())
          check(first().first === graph.branchBoolean().first)
          return "OK"
        }
        """
          .trimIndent(),
      )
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

          // Four 53-unit branches exceed the 192-unit limit. Only one fits the 64-unit target.
          val getters = impl.declaredMethods.filter { it.returnType == Branch::class.java }
          assertEquals(3, getters.size)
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
  fun wideInitializersShareTheMethodBudget() {
    checkGroupedBranches(switching = false)
  }

  @Test
  fun wideCycleDelegatesShareTheMethodBudget() {
    checkGroupedBranches(switching = false, cycle = true)
  }

  @Test
  fun wideSwitchCasesShareTheMethodBudget() {
    checkGroupedBranches(switching = true)
  }

  @Test
  fun factoriesShareStoredProviderArguments() {
    runDynamicBoxTest("SharedFactoryInputs") {
      appendLine("// FUNCTION_CHUNKING_FACTOR: 0.125")
      appendLine("// ENABLE_SWITCHING_PROVIDERS: false")
      repeat(6) { appendLine("@SingleIn(AppScope::class) @Inject class Input$it") }

      // Each cell passes six providers to create() for its nine constructor parameters.
      val inputs = List(9) { "p$it: Input${it % 6}" }.joinToString()
      appendLine("@Inject class Cell<T>($inputs)")
      repeat(16) { appendLine("class Key$it") }
      val cells = List(16) { "c$it: Cell<Key$it>" }.joinToString()
      appendLine("@Inject class Root($cells)")
      appendLine("@DependencyGraph(AppScope::class) interface Graph { val root: Provider<Root> }")
      appendLine(
        """
        fun box(): String {
          val graph = createGraph<Graph>()
          assertEquals(1, graph.javaClass.declaredMethods.count { it.returnType == Provider::class.java })
          check(graph.root() !== graph.root())
          return "OK"
        }
        """
          .trimIndent(),
      )
    }
  }

  /** All four provider fields fit the statement limit. Their combined expressions need helpers. */
  private fun checkGroupedBranches(switching: Boolean, cycle: Boolean = false) {
    runDynamicBoxTest("GroupedBranches") {
      appendLine("// ENABLE_SWITCHING_PROVIDERS: $switching")
      appendWideBranches(distinctLeaves = true, cycle = cycle, arity = 52)
      appendLine(
        """
        @DependencyGraph interface Graph {
          val a: Provider<Branch<A>>
          val b: Provider<Branch<B>>
          val c: Provider<Branch<C>>
          val d: Provider<Branch<D>>
        }

        fun box(): String {
          val graph = createGraph<Graph>()
          val first = graph.a
          check(created == 0)
          assertEquals(52, first().end)
          assertEquals(104, graph.b().end)
          assertEquals(156, graph.c().end)
          assertEquals(208, graph.d().end)
          assertEquals(260, first().end)
        """
          .trimIndent(),
      )

      if (switching) {
        appendLine("  val owner = first.javaClass")
        appendLine("  check(owner.declaredMethods.count { it.name.startsWith(\"invoke\") } > 1)")
      } else {
        appendLine("  check(graph.javaClass.declaredMethods.any { it.name.startsWith(\"init\") })")
      }

      appendLine("  return \"OK\"")
      appendLine("}")
    }
  }

  /** Generic specializations give each branch a distinct key with the same argument list. */
  private fun StringBuilder.appendWideBranches(
    distinctLeaves: Boolean = false,
    cycle: Boolean = false,
    arity: Int = 36,
  ) {
    appendLine("// FUNCTION_CHUNKING_FACTOR: 0.25")
    appendLine("private var created = 0")

    // Give each input a distinct key to keep a factory from sharing one provider.
    val parameters =
      if (distinctLeaves) {
        appendLine("@Inject class Leaf<K> { init { created++ } }")
        repeat(arity) { appendLine("class Key$it") }
        List(arity) { "p$it: Leaf<Pair<T, Key$it>>" }
      } else {
        appendLine("@Inject class Leaf { init { created++ } }")
        List(arity) { "p$it: Leaf" }
      }

    appendLine("interface Service { val end: Int }")
    if (cycle) {
      // The delegate's factory includes the inputs of the other node in its cycle.
      appendLine("@Inject class Inputs<T>(branch: Branch<T>, ${parameters.joinToString()})")
      appendLine("@Inject class Branch<T>(private val inputs: Provider<Inputs<T>>) : Service {")
      appendLine("  override val end: Int get() { inputs(); return created }")
      appendLine("}")
    } else {
      appendLine(
        "@Inject class Branch<T>(${parameters.joinToString()}) : Service { override val end = created }",
      )
    }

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
