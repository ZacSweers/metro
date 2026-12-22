// METRO_JVM_ONLY
// ENABLE_GRAPH_SHARDING: true
// KEYS_PER_GRAPH_SHARD: 2

@SingleIn(AppScope::class) @Inject class Config
@SingleIn(AppScope::class) @Inject class Controller(val config: Config, val listener: () -> Listener)
@SingleIn(AppScope::class) @Inject class Listener(val controller: Controller)
@SingleIn(AppScope::class) @Inject class Store(val config: Config)

@DependencyGraph(AppScope::class)
interface AppGraph {
  val controller: Controller
  val store: Store
}

fun box(): String {
  val graph = createGraph<AppGraph>()
  assertSame(graph.controller, graph.controller.listener().controller)
  assertSame(graph.controller.config, graph.store.config)

  // Store fits beside Config while Controller and Listener stay together.
  val shards = graph.javaClass.declaredClasses.count { it.simpleName.startsWith("Shard") }
  assertEquals(2, shards)
  return "OK"
}
