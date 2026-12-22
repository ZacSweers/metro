// METRO_JVM_ONLY
// ENABLE_DAGGER_INTEROP
// ENABLE_GRAPH_SHARDING: true
// KEYS_PER_GRAPH_SHARD: 2

@SingleIn(AppScope::class) @Inject class First
@SingleIn(AppScope::class) @Inject class Second

@DependencyGraph(AppScope::class)
interface AppGraph {
  val first: javax.inject.Provider<First>
  val second: javax.inject.Provider<Second>
}

fun box(): String {
  val graph = createGraph<AppGraph>()
  assertSame(graph.first.get(), graph.first.get())
  assertSame(graph.second.get(), graph.second.get())

  // Each binding needs a Metro provider and its javax.inject adapter.
  val shards = graph.javaClass.declaredClasses.filter { it.simpleName.startsWith("Shard") }
  assertEquals(2, shards.size)
  for (shard in shards) {
    val fields = shard.declaredFields.filterNot { java.lang.reflect.Modifier.isStatic(it.modifiers) }
    assertEquals(2, fields.size)
  }
  return "OK"
}
