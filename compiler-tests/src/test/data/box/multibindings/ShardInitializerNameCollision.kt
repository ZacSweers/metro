// KEYS_PER_GRAPH_SHARD: 2
// ENABLE_GRAPH_SHARDING: true
// MULTIBINDING_GETTER_THRESHOLD: 1

// The generated set initializer and the shared binding have the same suggested name.
@Inject class SetOfIntProviderInitializer(val numbers: Provider<Set<Int>>)
@Inject class Consumer(val first: SetOfIntProviderInitializer, val second: SetOfIntProviderInitializer)

@DependencyGraph
interface ExampleGraph {
  val consumer: Consumer
  val extra: Provider<String>
  val other: Provider<Long>

  @Provides @IntoSet fun one(): Int = 1
  @Provides @IntoSet fun two(): Int = 2
  @Provides fun extra(): String = "extra"
  @Provides fun other(): Long = 3L
}

fun box(): String {
  val graph = createGraph<ExampleGraph>()
  val consumer = graph.consumer
  assertEquals(setOf(1, 2), consumer.first.numbers())
  assertSame(consumer.first.numbers, consumer.second.numbers)
  assertEquals("extra", graph.extra())
  assertEquals(3L, graph.other())
  return "OK"
}
