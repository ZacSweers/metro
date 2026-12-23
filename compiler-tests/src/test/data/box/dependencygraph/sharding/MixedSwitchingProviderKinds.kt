// ENABLE_SUSPEND_PROVIDERS
// WITH_COROUTINES
// ENABLE_SWITCHING_PROVIDERS: true
// ENABLE_GRAPH_SHARDING: true
// KEYS_PER_GRAPH_SHARD: 2
// STATEMENTS_PER_INIT_FUN: 1

class Host(val name: String)
class Port(val number: Int)
@Inject class Address(val host: Host, val port: Port)

@DependencyGraph(AppScope::class)
interface AppGraph {
  val host: Provider<Host>
  val port: SuspendProvider<Port>
  val address: SuspendProvider<Address>

  @Provides @SingleIn(AppScope::class)
  fun provideHost(): Host = Host("localhost")

  @Provides @SingleIn(AppScope::class)
  suspend fun providePort(): Port = Port(8080)
}

fun box(): String {
  val graph = createGraph<AppGraph>()
  return runBlocking {
    val first = graph.address()
    val second = graph.address()

    assertNotSame(first, second)
    assertSame(graph.host(), first.host)
    assertSame(graph.port(), first.port)
    assertSame(first.host, second.host)
    assertSame(first.port, second.port)
    assertEquals("localhost", first.host.name)
    assertEquals(8080, first.port.number)
    "OK"
  }
}
