// MULTIBINDING_CHUNK_SIZE: 2
// ENABLE_SWITCHING_PROVIDERS: true
// ENABLE_GRAPH_SHARDING: true
// KEYS_PER_GRAPH_SHARD: 2

val reads = mutableListOf<Int>()

@SingleIn(AppScope::class) @Inject class First
@SingleIn(AppScope::class) @Inject class Second
@SingleIn(AppScope::class) @Inject class Third

@Inject class Consumer(val entries: Map<Int, Any>)

@DependencyGraph(AppScope::class)
interface AppGraph {
  val consumer: Provider<Consumer>
  val first: First
  val second: Second
  val third: Third

  @Provides @IntoMap @IntKey(1) fun a(first: First): Any = first.also { reads += 1 }
  @Provides @IntoMap @IntKey(2) fun b(second: Second): Any = second.also { reads += 2 }
  @Provides @IntoMap @IntKey(3) fun c(third: Third): Any = third.also { reads += 3 }
}

fun box(): String {
  val graph = createGraph<AppGraph>()
  reads.clear()
  val entries = graph.consumer().entries
  assertEquals(setOf(1, 2, 3), entries.keys)
  assertEquals(reads, entries.keys.toList())
  assertSame(graph.first, entries.getValue(1))
  assertSame(graph.second, entries.getValue(2))
  assertSame(graph.third, entries.getValue(3))
  assertNotSame(entries, graph.consumer().entries)
  return "OK"
}
