// METRO_JVM_ONLY
// ENABLE_DAGGER_INTEROP
// ENABLE_GRAPH_SHARDING: true
// KEYS_PER_GRAPH_SHARD: 2

@SingleIn(AppScope::class) @Inject class First
@SingleIn(AppScope::class) @Inject class Second(val first: First)
@SingleIn(AppScope::class) @Inject class Third(val first: First)

@DependencyGraph(AppScope::class)
interface AppGraph {
  val second: javax.inject.Provider<Second>
  val third: Third
}

fun box(): String {
  val graph = createGraph<AppGraph>()
  assertSame(graph.second.get().first, graph.third.first)

  // Third fits beside First while Second and its provider adapter share the other shard.
  val shards = graph.javaClass.declaredClasses.count { it.simpleName.startsWith("Shard") }
  assertEquals(2, shards)
  return "OK"
}
