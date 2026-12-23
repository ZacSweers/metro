// MULTIBINDING_CHUNK_SIZE: 2
// ENABLE_GRAPH_SHARDING: true
// KEYS_PER_GRAPH_SHARD: 2

@DependencyGraph
interface Parent {
  val items: Set<Int>
  val child: Child

  @Provides @IntoSet fun first(): Int = 1
  @Provides @ElementsIntoSet fun second(): Set<Int> = setOf(1, 2)
  @Provides @ElementsIntoSet fun third(): List<Int> = listOf(2, 3)
  @Provides @ElementsIntoSet fun fourth(): List<Int> = listOf(4)
}

@GraphExtension
interface Child {
  val items: () -> Set<Int>
  val grandchild: Grandchild

  @Provides @IntoSet fun fifth(): Int = 5
}

@GraphExtension
interface Grandchild {
  val items: Set<Int>

  @Provides @ElementsIntoSet fun sixth(): List<Int> = listOf(5, 6)
}

fun box(): String {
  val parent = createGraph<Parent>()
  val child = parent.child
  val grandchild = child.grandchild
  assertEquals(setOf(1, 2, 3, 4), parent.items)
  assertEquals(setOf(1, 2, 3, 4, 5), child.items())
  assertEquals(setOf(1, 2, 3, 4, 5, 6), grandchild.items)
  return "OK"
}
