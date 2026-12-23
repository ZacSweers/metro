// MULTIBINDING_CHUNK_SIZE: 2
// ENABLE_GRAPH_SHARDING: true
// KEYS_PER_GRAPH_SHARD: 1

class Entries<T>(val values: Map<Int, List<T>>)

// The static helper for this map must have its own copy of the graph type.
@DependencyGraph(AppScope::class)
interface Graph<T> {
  val entries: Entries<T>
  val values: List<T>

  @Provides @SingleIn(AppScope::class) fun values(): List<T> = mutableListOf()
  @Provides @SingleIn(AppScope::class) fun entries(map: Map<Int, List<T>>): Entries<T> = Entries(map)
  @Provides @IntoMap @IntKey(1) fun one(values: List<T>): List<T> = values
  @Provides @IntoMap @IntKey(2) fun two(): List<T> = emptyList()
  @Provides @IntoMap @IntKey(3) fun three(): List<T> = emptyList()
}

fun box(): String {
  val graph = createGraph<Graph<String>>()
  assertEquals(3, graph.entries.values.size)
  assertSame(graph.values, graph.entries.values.getValue(1))
  return "OK"
}
