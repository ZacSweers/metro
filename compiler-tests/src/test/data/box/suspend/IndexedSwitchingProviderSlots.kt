// ENABLE_SUSPEND_PROVIDERS
// TEST_SWITCHING_PROVIDER_MODES
// EXPECT_INDEXED_PROVIDER_SLOTS
// WITH_COROUTINES

import kotlinx.coroutines.yield

class Token
@Inject @SingleIn(AppScope::class) class Client(val token: Token?)
@Inject @SingleIn(AppScope::class) class Service(val client: Client)
@Inject @SingleIn(AppScope::class) class Repository(val service: Service)
@Inject @SingleIn(AppScope::class) class Store(val repository: Repository)
@Inject @SingleIn(AppScope::class) class Session(val store: Store)
@Inject @SingleIn(AppScope::class) class Account(val session: Session)
@Inject @SingleIn(AppScope::class) class Profile(val account: Account)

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
  val repository: SuspendProvider<Repository>
  val store: SuspendProvider<Store>
  val session: SuspendProvider<Session>
  val account: SuspendProvider<Account>
  val profile: SuspendProvider<Profile>
  suspend fun clientValue(): Client
}

fun box(): String = runBlocking {
  calls = 0
  val graph = createGraph<AppGraph>()
  val first = graph.profile
  val lazy = graph.token
  assertFalse(lazy.isInitialized())
  assertEquals(0, calls)

  val client = graph.clientValue()
  assertTrue(lazy.isInitialized())
  assertNull(lazy.await())
  assertSame(client, graph.client())
  assertSame(client, first().account.session.store.repository.service.client)
  assertSame(first, graph.profile)
  assertEquals(1, calls)
  "OK"
}
