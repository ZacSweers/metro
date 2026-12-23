// MULTIBINDING_CHUNK_SIZE: 2
// ENABLE_GRAPH_SHARDING: true
// KEYS_PER_GRAPH_SHARD: 2

@DependencyGraph
interface AppGraph {
  val numbers: Set<Int>
  val labels: Map<Int, String>
  val providers: Map<Int, Provider<String>>
  val child: ChildGraph

  @Provides @IntoSet fun one(): Int = 1
  @Provides @IntoSet fun two(): Int = 2
  @Provides @IntoSet fun three(): Int = 3

  @Provides @IntoMap @IntKey(1) fun first(): String = "one"
  @Provides @IntoMap @IntKey(2) fun second(): String = "two"
  @Provides @IntoMap @IntKey(3) fun third(): String = "three"
}

@GraphExtension
interface ChildGraph {
  val numbers: Set<Int>
  val labels: Map<Int, String>
  val providers: Map<Int, Provider<String>>
  val grandchild: GrandchildGraph
}

@GraphExtension
interface GrandchildGraph {
  val numbers: Set<Int>
  val labels: Map<Int, String>
  val providers: Map<Int, Provider<String>>

  @Provides @IntoSet fun four(): Int = 4
  @Provides @IntoMap @IntKey(4) fun fourth(): String = "four"
}

fun box(): String {
  val graph = createGraph<AppGraph>()
  val child = graph.child
  val expected = mapOf(1 to "one", 2 to "two", 3 to "three")
  assertEquals(expected.keys, child.numbers)
  assertEquals(expected, child.labels)
  val parentProviders = graph.providers
  val childProviders = child.providers
  assertNotSame(parentProviders, childProviders)
  for (key in expected.keys) {
    assertSame(parentProviders.getValue(key), childProviders.getValue(key))
  }
  val grandchild = child.grandchild
  val extended = expected + (4 to "four")
  assertEquals(extended.keys, grandchild.numbers)
  assertEquals(extended, grandchild.labels)
  assertEquals(extended, grandchild.providers.mapValues { it.value() })
  assertEquals(expected, graph.labels)
  return "OK"
}
