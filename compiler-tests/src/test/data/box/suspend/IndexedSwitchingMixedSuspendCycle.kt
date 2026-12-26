// ENABLE_SUSPEND_PROVIDERS
// TEST_SWITCHING_PROVIDER_MODES
// EXPECT_INDEXED_PROVIDER_SLOTS
// INDEXED_BINDING_CACHE_THRESHOLD: 1
// STATEMENTS_PER_INIT_FUN: 1

class Token
@Inject @SingleIn(AppScope::class)
class Client(val token: Token, val session: SuspendProvider<Session>)
@Inject class Session(val client: Client)
// User can use a provider slot even though the cycle needs a delegate.
@Inject @SingleIn(AppScope::class) class User(val session: Session)

@DependencyGraph(AppScope::class)
interface AppGraph {
  val token: SuspendProvider<Token>
  val client: SuspendProvider<Client>
  val session: SuspendProvider<Session>
  val user: SuspendProvider<User>

  @Provides suspend fun provideToken(): Token = Token()
}

fun box(): String = runBlocking {
  val graph = createGraph<AppGraph>()
  val user = graph.user()
  val client = user.session.client
  val session = client.session()
  assertSame(user, graph.user())
  assertSame(client, graph.client())
  assertSame(client, session.client)
  assertSame(client, graph.session().client)
  assertNotSame(session, client.session())
  assertNotSame(client.token, graph.token())
  "OK"
}
