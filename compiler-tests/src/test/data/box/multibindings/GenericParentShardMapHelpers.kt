// ENABLE_GRAPH_SHARDING: true
// KEYS_PER_GRAPH_SHARD: 1
// MULTIBINDING_CHUNK_SIZE: 2

@SingleIn(AppScope::class) @Inject class Token

@DependencyGraph(AppScope::class)
interface Parent<T> {
  val token: Token
  val labels: Provider<Map<Int, String>>
  val child: Child

  companion object {
    @Provides @IntoMap @IntKey(1) fun first(): String = "one"
    @Provides @IntoMap @IntKey(2) fun second(): String = "two"
    @Provides @IntoMap @IntKey(3) fun third(): String = "three"
  }
}

@GraphExtension
interface Child {
  val labels: Provider<Map<Int, String>>

  @Provides @IntoMap @IntKey(4) fun fourth(): String = "four"
}

fun box(): String {
  val parent = createGraph<Parent<String>>()
  val expected = mapOf(1 to "one", 2 to "two", 3 to "three")
  assertEquals(expected, parent.labels())
  assertEquals(expected + (4 to "four"), parent.child.labels())
  return "OK"
}
