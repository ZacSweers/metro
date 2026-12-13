// MULTIBINDING_CHUNK_SIZE: 2
// ENABLE_SUSPEND_PROVIDERS

var reads = 0

@DependencyGraph
interface AppGraph {
  val handlers: Map<Int, suspend () -> String>
  val handlerMap: () -> Map<Int, suspend () -> String>
  val providers: Provider<Map<Int, SuspendProvider<String>>>
  val numbers: suspend () -> Set<Int>
  val lazyNumbers: SuspendLazy<Set<Int>>
  val labels: SuspendProvider<Map<String, Int>>

  @Provides @IntoMap @IntKey(1) suspend fun first(): String = "one".also { reads++ }
  @Provides @IntoMap @IntKey(2) fun second(): String = "two".also { reads++ }
  @Provides @IntoMap @IntKey(3) suspend fun third(): String = "three".also { reads++ }

  @Provides @IntoSet fun one(): Int = 1
  @Provides @IntoSet fun two(): Int = 2
  @Provides @IntoSet fun three(): Int = 3

  @Provides @IntoMap @StringKey("one") fun a(): Int = 1
  @Provides @IntoMap @StringKey("two") fun b(): Int = 2
  @Provides @IntoMap @StringKey("three") fun c(): Int = 3
}

fun box(): String = runBlocking {
  reads = 0
  val graph = createGraph<AppGraph>()
  val handlers = graph.handlers
  val providers = graph.providers()
  assertSame(handlers, graph.handlerMap())
  assertSame(providers, graph.providers())
  assertEquals(0, reads)

  val expected = mapOf(1 to "one", 2 to "two", 3 to "three")
  assertEquals(expected, handlers.mapValues { it.value() })
  assertEquals(expected, providers.mapValues { it.value() })
  assertEquals(6, reads)

  assertEquals(expected.keys, graph.numbers())
  assertEquals(expected.keys, graph.lazyNumbers.await())
  assertEquals(mapOf("one" to 1, "two" to 2, "three" to 3), graph.labels())
  "OK"
}
