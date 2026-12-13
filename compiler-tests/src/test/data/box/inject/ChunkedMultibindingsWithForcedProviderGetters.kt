// MULTIBINDING_CHUNK_SIZE: 2
// FORCE_PROVIDER_GETTERS: true
// MULTIBINDING_GETTER_THRESHOLD: 1
// ENABLE_GRAPH_SHARDING: true
// KEYS_PER_GRAPH_SHARD: 2

@Inject class Item

@DependencyGraph
interface AppGraph {
  val items: Provider<Set<Item>>
  val byId: Provider<Map<Int, Item>>
  val providers: Provider<Map<Int, Provider<Item>>>

  @Binds @IntoSet fun one(item: Item): Item
  @Binds @IntoSet fun two(item: Item): Item
  @Binds @IntoSet fun three(item: Item): Item

  @Binds @IntoMap @IntKey(1) fun first(item: Item): Item
  @Binds @IntoMap @IntKey(2) fun second(item: Item): Item
  @Binds @IntoMap @IntKey(3) fun third(item: Item): Item
}

fun box(): String {
  val graph = createGraph<AppGraph>()
  assertNotSame(graph.items, graph.items)
  assertNotSame(graph.byId, graph.byId)
  assertEquals(3, graph.items().size)
  assertEquals(setOf(1, 2, 3), graph.byId().keys)

  assertSame(graph.providers, graph.providers)
  val entries = graph.providers()
  assertSame(entries, graph.providers())
  assertEquals(setOf(1, 2, 3), entries.keys)

  for (provider in entries.values) {
    assertNotSame(provider(), provider())
  }

  return "OK"
}
