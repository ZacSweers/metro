// ENABLE_SUSPEND_PROVIDERS
// TEST_SWITCHING_PROVIDER_MODES
// INDEXED_BINDING_CACHE_THRESHOLD: 3
// EXPECT_INDEXED_PROVIDER_SLOTS
// WITH_COROUTINES

import kotlinx.coroutines.yield

class Token
@Inject @SingleIn(AppScope::class) class Client(val token: Token?)
@Inject @SingleIn(AppScope::class) class Service(val client: Client)

var calls = 0

@DependencyGraph(AppScope::class)
interface AppGraph {
  @Provides @SingleIn(AppScope::class)
  suspend fun provideToken(): Token? {
    calls++
    yield()
    return null
  }

  val token: SuspendLazy<Token?>
  val client: SuspendProvider<Client>
  val service: SuspendProvider<Service>
  suspend fun clientValue(): Client
}

fun box(): String = runBlocking {
  calls = 0
  val graph = createGraph<AppGraph>()
  val service = graph.service
  val lazy = graph.token
  assertFalse(lazy.isInitialized())
  assertEquals(0, calls)

  val client = graph.clientValue()
  assertTrue(lazy.isInitialized())
  assertNull(lazy.await())
  assertSame(client, graph.client())
  assertSame(client, service().client)
  assertSame(service, graph.service)
  assertEquals(1, calls)
  "OK"
}
