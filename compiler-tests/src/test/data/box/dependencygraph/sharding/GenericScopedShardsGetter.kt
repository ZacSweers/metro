// FORCE_PROVIDER_GETTERS: true
// ENABLE_GRAPH_SHARDING: true
// KEYS_PER_GRAPH_SHARD: 1

class Item<T>(val values: List<T>)

// An unscoped provider getter in one shard reads a scoped binding in another.
@DependencyGraph(AppScope::class)
interface Graph<T> {
  val values: List<T>
  val item: Provider<Item<T>>
  val direct: Item<T>

  @Provides @SingleIn(AppScope::class) fun values(): List<T> = mutableListOf()
  @Provides fun item(values: List<T>): Item<T> = Item(values)
}

fun box(): String {
  val graph = createGraph<Graph<String>>()
  assertSame(graph.direct.values, graph.item().values)
  assertNotSame(graph.item, graph.item)
  return "OK"
}
