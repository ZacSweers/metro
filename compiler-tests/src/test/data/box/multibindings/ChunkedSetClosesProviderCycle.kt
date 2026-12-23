// MULTIBINDING_CHUNK_SIZE: 2
// ENABLE_GRAPH_SHARDING: true
// KEYS_PER_GRAPH_SHARD: 2

class Item(val id: Int, val siblings: (() -> Set<Item>)? = null)

@DependencyGraph
interface AppGraph {
  val items: Set<Item>

  @Provides @IntoSet fun first(items: () -> Set<Item>): Item = Item(1, items)
  @Provides @IntoSet fun second(): Item = Item(2)
  @Provides @ElementsIntoSet fun rest(): List<Item> = listOf(Item(3), Item(4))
}

fun box(): String {
  val items = createGraph<AppGraph>().items
  val first = items.single { it.id == 1 }
  val next = checkNotNull(first.siblings)()
  assertNotSame(items, next)
  assertEquals(setOf(1, 2, 3, 4), next.map { it.id }.toSet())
  return "OK"
}
