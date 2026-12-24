// ENABLE_GRAPH_SHARDING: true
// KEYS_PER_GRAPH_SHARD: 1

// The second shard reads a generic binding from the first.
@DependencyGraph(AppScope::class)
interface GenericScopedGraph<T> {
  val values: List<T>
  val nested: List<List<T>>

  @SingleIn(AppScope::class) @Provides fun values(): List<T> = mutableListOf()
  @SingleIn(AppScope::class) @Provides fun nested(values: List<T>): List<List<T>> = listOf(values)
}

fun box(): String {
  val graph = createGraph<GenericScopedGraph<String>>()
  assertSame(graph.values, graph.nested.single())
  assertSame(graph.nested, graph.nested)
  return "OK"
}
