// ENABLE_SWITCHING_PROVIDERS: true
// INDEXED_BINDING_CACHE: ALL
// ENABLE_SUSPEND_PROVIDERS
// WITH_COROUTINES
// STATEMENTS_PER_INIT_FUN: 4
// CHECK_BYTECODE_TEXT
// FILE: Graph.kt

import kotlinx.coroutines.yield

@Inject @SingleIn(AppScope::class) class Host
@Inject @SingleIn(AppScope::class) class Endpoint(val host: Host)
@Inject @SingleIn(AppScope::class) class Client(val endpoint: Endpoint)
@Inject @SingleIn(AppScope::class) class Service(val client: Client)
@Inject @SingleIn(AppScope::class) class Repository(val service: Service)
@Inject @SingleIn(AppScope::class) class Store(val repository: Repository)
@Inject @SingleIn(AppScope::class) class Session(val store: Store)
@Inject @SingleIn(AppScope::class) class Account(val session: Session)

class Credentials
class Token
@Inject @SingleIn(AppScope::class) class Profile(val token: Token?)
@Inject @SingleIn(AppScope::class) class User(val profile: Profile)
@Inject @SingleIn(AppScope::class) class State(val user: User)
@Inject @SingleIn(AppScope::class) class Model(val state: State)
@Inject @SingleIn(AppScope::class) class Presenter(val model: Model)
@Inject @SingleIn(AppScope::class) class Screen(val presenter: Presenter)
@Inject @SingleIn(AppScope::class) class Router(val screen: Screen)

var calls = 0

@DependencyGraph(AppScope::class)
interface AppGraph {
  val account: Account
  suspend fun credentials(): Credentials
  suspend fun token(): Token?
  suspend fun router(): Router

  @Provides @SingleIn(AppScope::class)
  suspend fun provideCredentials(): Credentials = Credentials()

  @Provides @SingleIn(AppScope::class)
  suspend fun provideToken(account: Account, credentials: suspend () -> Credentials): Token? {
    calls++
    yield()
    check(account === this.account)
    check(credentials() === this.credentials())
    return null
  }
}

// FILE: Test.kt

fun box(): String = runBlocking {
  calls = 0
  val graph = createGraph<AppGraph>()
  val account = graph.account
  val router = graph.router()
  assertNull(router.screen.presenter.model.state.user.profile.token)
  assertNull(graph.token())
  assertEquals(1, calls)
  assertSame(account, graph.account)
  assertSame(router, graph.router())
  "OK"
}

// Credentials keeps a provider at ID 8. Its field brings the total to five.
// @AppGraph$Impl.class:
// 1 NEW dev/zacsweers/metro/internal/IndexedBindingCache
// 1 NEW dev/zacsweers/metro/internal/SuspendIndexedBindingCache
// 1 INVOKE.*SuspendDoubleCheck(\$Companion)?\.switchingProvider
// 1 INVOKE.*AppGraph\$Impl\.init2 \(\)V
