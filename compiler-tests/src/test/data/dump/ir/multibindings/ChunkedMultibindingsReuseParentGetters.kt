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
