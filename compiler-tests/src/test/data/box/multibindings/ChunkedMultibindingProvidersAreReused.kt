// MULTIBINDING_CHUNK_SIZE: 2
// MULTIBINDING_GETTER_THRESHOLD: 1
// ENABLE_GRAPH_SHARDING: true
// KEYS_PER_GRAPH_SHARD: 2

class Item(val id: Int)

@Inject
class Consumer(val items: Provider<Set<Item>>, val byId: Provider<Map<Int, Item>>)

@DependencyGraph
interface AppGraph {
  val consumer: Consumer
  val items: Provider<Set<Item>>
  val byId: Provider<Map<Int, Item>>
  val providers: Provider<Map<Int, Provider<Item>>>
  val lazyItems: Lazy<Set<Item>>
  val lazyById: Lazy<Map<Int, Item>>

  @Provides @IntoSet fun one(): Item = Item(1)
  @Provides @IntoSet fun two(): Item = Item(2)
  @Provides @ElementsIntoSet fun more(): List<Item> = listOf(Item(3), Item(4))

  @Provides @IntoMap @IntKey(1) fun first(): Item = Item(1)
  @Provides @IntoMap @IntKey(2) fun second(): Item = Item(2)
  @Provides @IntoMap @IntKey(3) fun third(): Item = Item(3)
}

fun box(): String {
  val graph = createGraph<AppGraph>()
  val consumer = graph.consumer
  assertSame(graph.items, consumer.items)
  assertSame(graph.byId, consumer.byId)

  val items = graph.items()
  assertNotSame(items, consumer.items())
  val ids = items.map { it.id }
  assertEquals(setOf(1, 2), ids.take(2).toSet())
  assertEquals(listOf(3, 4), ids.drop(2))

  val entries = graph.byId()
  assertNotSame(entries, consumer.byId())
  assertEquals(setOf(1, 2, 3), entries.keys)

  val lazyItems = graph.lazyItems
  val lazyById = graph.lazyById
  assertFalse(lazyItems.isInitialized())
  assertFalse(lazyById.isInitialized())
  assertEquals(ids, lazyItems.value.map { it.id })
  assertEquals(entries.keys, lazyById.value.keys)

  val providers = graph.providers()
  assertSame(providers, graph.providers())
  assertEquals(entries.keys, providers.keys)

  for ((key, item) in entries) {
    assertEquals(key, item.id)
    val provider = providers.getValue(key)
    val provided = provider()
    assertEquals(key, provided.id)
    assertNotSame(provided, provider())
  }

  return "OK"
}
