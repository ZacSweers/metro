// ENABLE_SWITCHING_PROVIDERS: false
// CHECK_BYTECODE_TEXT
// FILE: Graph.kt

var factoriesCreated = 0

@Inject class Client

@AssistedInject class Screen(@Assisted val id: Int, val client: Client)

@AssistedFactory
abstract class ScreenFactory {
  init {
    factoriesCreated++
  }

  abstract fun create(id: Int): Screen
}

@DependencyGraph
interface Graph {
  val factories: Set<ScreenFactory>

  @Provides @IntoSet fun contribute(factory: ScreenFactory): ScreenFactory = factory
}

// FILE: Test.kt

fun box(): String {
  factoriesCreated = 0
  val graph = createGraph<Graph>()
  assertEquals(1, factoriesCreated)
  val factory = graph.factories.single()
  assertSame(factory, graph.factories.single())
  assertEquals(1, factoriesCreated)
  assertNotSame(factory.create(1), factory.create(1))
  return "OK"
}

// The graph stores the helper's provider once. Each set reads the same factory.
// @Graph$Impl.class:
// 1 PUTFIELD .* : Ldev/zacsweers/metro/Provider;
// 1 INVOKE.*ScreenFactory\$Impl.*\.create
// 1 INVOKE.*Screen\$MetroFactory.*\.create
// 1 INVOKEINTERFACE dev/zacsweers/metro/Provider\.invoke
// 0 INVOKE.*DoubleCheck
// 0 INVOKE.*SingleCheckSwitchingProvider
