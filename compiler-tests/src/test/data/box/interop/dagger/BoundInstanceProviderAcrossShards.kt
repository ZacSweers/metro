// ENABLE_DAGGER_INTEROP
// ENABLE_GRAPH_SHARDING: true
// KEYS_PER_GRAPH_SHARD: 1

class Value
@SingleIn(AppScope::class) @Inject class Other

@DependencyGraph(AppScope::class)
interface AppGraph {
  val valueProvider: javax.inject.Provider<Value>
  val other: Other

  @DependencyGraph.Factory
  fun interface Factory {
    fun create(@Provides value: Value): AppGraph
  }
}

fun box(): String {
  val value = Value()
  val graph = createGraphFactory<AppGraph.Factory>().create(value)
  assertSame(value, graph.valueProvider.get())
  assertSame(graph.valueProvider, graph.valueProvider)
  assertSame(graph.other, graph.other)
  return "OK"
}
