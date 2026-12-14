// METRO_JVM_ONLY
// MULTIBINDING_CHUNK_SIZE: 2
// ENABLE_GRAPH_SHARDING: true
// KEYS_PER_GRAPH_SHARD: 2

@SingleIn(AppScope::class) @Inject class First
@SingleIn(AppScope::class) @Inject class Second

@SingleIn(AppScope::class) @Inject class Third
@SingleIn(AppScope::class) @Inject class Fourth

@DependencyGraph(AppScope::class)
interface AppGraph {
  val first: First
  val second: Second
  val third: Third
  val fourth: Fourth
  val numbers: Set<Int>

  @Provides @IntoSet fun one(): Int = 1
  @Provides @IntoSet fun two(): Int = 2
  @Provides @IntoSet fun three(): Int = 3
  @Provides @IntoSet fun four(): Int = 4
  @Provides @IntoSet fun five(): Int = 5
}

fun box(): String {
  val graph = createGraph<AppGraph>()
  assertEquals(setOf(1, 2, 3, 4, 5), graph.numbers)
  val propertyShards = graph.javaClass.declaredClasses.filter { it.simpleName.matches(Regex("Shard[0-9]+")) }
  assertTrue(propertyShards.isNotEmpty())
  for (shard in propertyShards) {
    assertTrue(shard.declaredMethods.none { it.name.startsWith("addMultibindingChunk") }, shard.name)
  }
  return "OK"
}
