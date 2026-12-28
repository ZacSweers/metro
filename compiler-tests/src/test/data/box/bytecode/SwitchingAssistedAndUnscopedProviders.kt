// ENABLE_SWITCHING_PROVIDERS: true
// CHECK_BYTECODE_TEXT
// FILE: Graph.kt

interface Client
@Inject class RealClient : Client

@AssistedInject class Screen(@Assisted val id: Int, val client: Client)

@AssistedFactory
interface ScreenFactory {
  fun create(id: Int): Screen
}

@DependencyGraph
interface Graph {
  @Binds val RealClient.bind: Client

  val client: Provider<Client>
  val realClient: Provider<RealClient>
  val factory: Provider<ScreenFactory>
}

// FILE: Test.kt

fun box(): String {
  val graph = createGraph<Graph>()
  val factory = graph.factory()
  assertSame(factory, graph.factory())
  assertSame<Provider<*>>(graph.client, graph.realClient)
  assertNotSame(graph.client(), factory.create(1).client)
  return "OK"
}

// The client provider also dispatches calls from the assisted factory cache.
// @Graph$Impl.class:
// 1 NEW Graph\$Impl\$SwitchingProvider
// 1 INVOKE(STATIC|VIRTUAL) dev/zacsweers/metro/internal/SingleCheckSwitchingProvider(\$Companion)?\.provider
