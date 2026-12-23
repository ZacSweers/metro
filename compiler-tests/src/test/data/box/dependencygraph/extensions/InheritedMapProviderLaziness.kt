// MULTIBINDING_CHUNK_SIZE: 2
// ENABLE_GRAPH_SHARDING: true
// KEYS_PER_GRAPH_SHARD: 2
// ENABLE_SWITCHING_PROVIDERS: true

private var calls = 0

class Client(val name: String)
@Inject class Repository(val client: Client)

@DependencyGraph
interface Parent {
  val entries: Map<Int, String>
  val providers: Map<Int, Provider<String>>
  val child: Child

  @Provides fun client(): Client = Client("parent")
  @Provides @IntoMap @IntKey(1) fun first(repository: Repository): String {
    calls++
    return repository.client.name
  }
  @Provides @IntoMap @IntKey(2) fun second(): String = "two"
  @Provides @IntoMap @IntKey(3) fun third(): String = "three"
}

@GraphExtension
interface Child {
  val entries: Map<Int, String>
  val providers: Map<Int, Provider<String>>

  @Provides fun client(): Client = Client("child")
  @Provides @IntoMap @IntKey(4) fun fourth(): String = "four"
}

fun box(): String {
  val parent = createGraph<Parent>()
  val child = parent.child
  val parentProvider = parent.providers.getValue(1)
  val childProvider = child.providers.getValue(1)

  assertEquals(0, calls)
  assertEquals("child", childProvider())
  assertEquals("parent", parentProvider())
  assertEquals(2, calls)
  assertEquals(mapOf(1 to "child", 2 to "two", 3 to "three", 4 to "four"), child.entries)
  assertEquals(mapOf(1 to "parent", 2 to "two", 3 to "three"), parent.entries)
  assertEquals(4, calls)
  assertEquals("child", childProvider())
  assertEquals(5, calls)
  return "OK"
}
