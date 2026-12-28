// TEST_SWITCHING_PROVIDER_MODES
// ENABLE_GRAPH_SHARDING: true
// INDEXED_BINDING_CACHE_THRESHOLD: 2
// KEYS_PER_GRAPH_SHARD: 2
// STATEMENTS_PER_INIT_FUN: 1

private var missingCalls = 0

// The second shard reads Host and the nullable string from the first.
class Host<T>(val graph: AppGraph<T>)
@Inject @SingleIn(AppScope::class) class Client<T>(val host: Host<T>, val missing: String?)
@Inject @SingleIn(AppScope::class) class Service<T>(val client: Client<T>, val missing: String?)

@DependencyGraph(AppScope::class)
interface AppGraph<T> {
  val service: Service<T>
  val host: Host<T>
  val missing: String?

  @Provides @SingleIn(AppScope::class)
  fun provideHost(): Host<T> = Host(this)

  @Provides @SingleIn(AppScope::class)
  fun provideMissing(): String? {
    missingCalls++
    return null
  }
}

fun box(): String {
  missingCalls = 0
  val graph = createGraph<AppGraph<String>>()
  assertEquals(0, missingCalls)

  assertSame(graph.host, graph.service.client.host)
  assertSame(graph, graph.host.graph)
  assertNull(graph.service.client.missing)
  assertNull(graph.service.missing)
  assertNull(graph.missing)
  assertEquals(1, missingCalls)

  val other = createGraph<AppGraph<Int>>()
  assertNull(other.service.missing)
  assertSame(other, other.service.client.host.graph)
  assertEquals(2, missingCalls)
  return "OK"
}
