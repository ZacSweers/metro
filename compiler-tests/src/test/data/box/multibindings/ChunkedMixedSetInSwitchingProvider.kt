// MULTIBINDING_CHUNK_SIZE: 2
// ENABLE_SWITCHING_PROVIDERS: true
// ENABLE_GRAPH_SHARDING: true
// KEYS_PER_GRAPH_SHARD: 1

@Inject class Consumer(val items: Set<Int>)

private var reads = 0

@DependencyGraph
interface AppGraph {
  val consumer: () -> Consumer

  @Provides @IntoSet fun first(): Int = 1
  @Provides @IntoSet fun second(): Int = 2
  @Provides @ElementsIntoSet fun third(): List<Int> = listOf(2, 3).also { reads++ }
  @Provides @ElementsIntoSet fun fourth(): List<Int> = listOf(4).also { reads++ }
  @Provides @ElementsIntoSet fun fifth(): List<Int> = listOf(5).also { reads++ }
}

fun box(): String {
  reads = 0
  val consumer = createGraph<AppGraph>().consumer
  assertEquals(0, reads)
  assertEquals(setOf(1, 2, 3, 4, 5), consumer().items)
  assertEquals(3, reads)
  assertEquals(setOf(1, 2, 3, 4, 5), consumer().items)
  assertEquals(6, reads)
  return "OK"
}
