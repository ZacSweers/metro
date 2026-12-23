// ENABLE_GRAPH_SHARDING: true
// KEYS_PER_GRAPH_SHARD: 1
// MULTIBINDING_CHUNK_SIZE: 2

@SingleIn(AppScope::class) @Inject class Token

@DependencyGraph(AppScope::class)
interface Parent<T> {
  val token: Token
  val labels: Provider<Map<Int, String>>
  val child: Child

  @Provides fun label(): String = "parent"
  @Provides @IntoMap @IntKey(1) fun first(label: String): String = label
  @Provides @IntoMap @IntKey(2) private fun second(): String = "two"
  @Provides @IntoMap @IntKey(3) fun third(): String = "three"
}

@GraphExtension
interface Child {
  val labels: Provider<Map<Int, String>>

  // The override forces the child to build the first chunk with its own dependencies.
  @Provides fun label(): String = "child"
  @Provides @IntoMap @IntKey(4) fun fourth(): String = "four"
}

fun box(): String {
  val parent = createGraph<Parent<String>>()
  val expected = mapOf(1 to "parent", 2 to "two", 3 to "three")
  assertEquals(expected, parent.labels())
  val labels = parent.child.labels
  assertEquals(expected + mapOf(1 to "child", 4 to "four"), labels())
  assertNotSame(labels(), labels())
  return "OK"
}
