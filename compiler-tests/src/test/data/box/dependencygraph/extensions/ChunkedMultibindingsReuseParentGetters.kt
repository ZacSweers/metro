// MULTIBINDING_CHUNK_SIZE: 2
// ENABLE_GRAPH_SHARDING: true
// KEYS_PER_GRAPH_SHARD: 2
// CHECK_BYTECODE_TEXT
// FILE: Graph.kt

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
  val labels: Map<Int, String>

  @Provides @IntoMap @IntKey(4) fun fourth(): String = "four"
}

// FILE: Test.kt
fun box(): String {
  val graph = createGraph<AppGraph>()
  val child = graph.child
  val expected = mapOf(1 to "one", 2 to "two", 3 to "three")
  assertEquals(expected.keys, child.numbers)
  assertEquals(expected, child.labels)
  assertSame(graph.providers, child.providers)
  assertEquals(expected + (4 to "four"), child.grandchild.labels)
  return "OK"
}

// @AppGraph$Impl$ChildGraphImpl.class:
// 1 AppGraph\$Impl\$Shard.*getSetOfInt
// 1 AppGraph\$Impl\$Shard.*getMapOfIntToString
// 1 AppGraph\$Impl\$Shard.*mapOfIntToStringProvider
// 0 addMultibindingChunk
// @AppGraph$Impl$ChildGraphImpl$GrandchildGraphImpl.class:
// 2 private final addMultibindingChunk
