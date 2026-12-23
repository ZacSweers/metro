// METRO_JVM_ONLY
// MULTIBINDING_CHUNK_SIZE: 2
// ENABLE_GRAPH_SHARDING: true
// KEYS_PER_GRAPH_SHARD: 1

@DependencyGraph
interface AppGraph {
  val labels: Map<Int, String>
  val child: ChildGraph

  @Provides @IntoMap @IntKey(1) fun first(): String = "one"
  @Provides @IntoMap @IntKey(2) fun second(): String = "two"
  @Provides @IntoMap @IntKey(3) fun third(): String = "three"
}

@GraphExtension
interface ChildGraph {
  val labels: Provider<Map<Int, String>>
  val grandchild: GrandchildGraph

  @Provides @IntoMap @IntKey(4) fun fourth(): String = "four"
}

@GraphExtension
interface GrandchildGraph {
  val labels: Map<Int, String>

  @Provides @IntoMap @IntKey(5) fun fifth(): String = "five"
}

fun box(): String {
  val graph = createGraph<AppGraph>()
  val child = graph.child
  val grandchild = child.grandchild
  val expected = mapOf(1 to "one", 2 to "two", 3 to "three")
  assertEquals(expected, graph.labels)
  assertEquals(expected + (4 to "four"), child.labels())
  assertEquals(expected + mapOf(4 to "four", 5 to "five"), grandchild.labels)

  // Only the two entries added below AppGraph need new helpers for the direct map.
  val impl = grandchild.javaClass
  val helpers = (impl.declaredClasses.toList() + impl).sumOf { owner ->
    owner.declaredMethods.count { it.name.startsWith("addMultibindingChunk") }
  }
  assertEquals(2, helpers)
  return "OK"
}
