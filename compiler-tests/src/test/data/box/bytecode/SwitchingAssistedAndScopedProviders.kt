// ENABLE_SWITCHING_PROVIDERS: true
// CHECK_BYTECODE_TEXT
// FILE: Graph.kt

@SingleIn(AppScope::class) @Inject class Client

@AssistedInject class Screen(@Assisted val id: Int, val client: Client)

@AssistedFactory
interface ScreenFactory {
  fun create(id: Int): Screen
}

@DependencyGraph(AppScope::class)
interface Graph {
  val factory: Provider<ScreenFactory>
  val client: Provider<Client>
}

// FILE: Test.kt

fun box(): String {
  val graph = createGraph<Graph>()
  assertFalse(graph.factory is Lazy<*>)
  assertTrue(graph.client is Lazy<*>)
  val factory = graph.factory()
  assertSame(factory, graph.factory())
  assertSame(graph.client(), factory.create(1).client)
  return "OK"
}

// The factory and scoped client use different caches on the same dispatcher.
// @Graph$Impl.class:
// 1 NEW Graph\$Impl\$SwitchingProvider
// 1 INVOKE(STATIC|VIRTUAL) dev/zacsweers/metro/internal/SingleCheckSwitchingProvider(\$Companion)?\.provider
// 1 INVOKE(STATIC|VIRTUAL) dev/zacsweers/metro/internal/DoubleCheck(\$Companion)?\.switchingProvider
