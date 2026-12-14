// METRO_JVM_ONLY
// MULTIBINDING_CHUNK_SIZE: 2
// ENABLE_GRAPH_SHARDING: true
// KEYS_PER_GRAPH_SHARD: 2

@DependencyGraph
interface LongGraphNameLongGraphNameLongGraphNameLongGraphNameLongGraphNameLongGraphNameLongGraphNameLongGraphNameLongGraphNameLongGraphNameLongGraphNameLongGraphNameLongGraphNameLongGraphNameLongGraphNameLongGraphNameRoot {
  val numbers: Set<Int>
  val child: ChildGraph

  @Provides @IntoSet fun one(): Int = 1
  @Provides @IntoSet fun two(): Int = 2
  @Provides @IntoSet fun three(): Int = 3
  @Provides @IntoSet fun four(): Int = 4
  @Provides @IntoSet fun five(): Int = 5
}

@GraphExtension
interface ChildGraph {
  val numbers: Set<Int>

  @Provides @IntoSet fun six(): Int = 6
}

fun box(): String {
  val graph = createGraph<LongGraphNameLongGraphNameLongGraphNameLongGraphNameLongGraphNameLongGraphNameLongGraphNameLongGraphNameLongGraphNameLongGraphNameLongGraphNameLongGraphNameLongGraphNameLongGraphNameLongGraphNameLongGraphNameRoot>()
  assertEquals(setOf(1, 2, 3, 4, 5), graph.numbers)
  val child = graph.child
  assertNotEquals(graph.javaClass, child.javaClass.enclosingClass)
  assertEquals(setOf(1, 2, 3, 4, 5, 6), child.numbers)
  val shard = graph.javaClass.declaredClasses.first { it.simpleName.startsWith("MultibindingShard") }
  assertFalse(java.lang.reflect.Modifier.isPrivate(shard.modifiers))
  return "OK"
}
