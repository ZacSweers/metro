// TEST_SWITCHING_PROVIDER_MODES
// EXPECT_MIXED_INDEXED_SLOTS
// INDEXED_BINDING_CACHE_THRESHOLD: 2

@Inject @SingleIn(AppScope::class) class Client
@Inject @SingleIn(AppScope::class) class Clock
@Inject @SingleIn(AppScope::class) class Service(val client: Client)
@Inject @SingleIn(AppScope::class) class Store

// Both groups reach the threshold. Service also reads Client directly.
@DependencyGraph(AppScope::class)
interface AppGraph {
  val client: Lazy<Client>
  val clock: Lazy<Clock>
  val service: Service
  val store: Store
}

fun box(): String {
  val graph = createGraph<AppGraph>()
  val client = graph.client
  assertFalse(client.isInitialized())

  val service = graph.service
  assertTrue(client.isInitialized())
  assertSame(client.value, service.client)
  assertSame(service, graph.service)
  assertSame(graph.store, graph.store)
  assertSame(graph.clock.value, graph.clock.value)
  return "OK"
}
