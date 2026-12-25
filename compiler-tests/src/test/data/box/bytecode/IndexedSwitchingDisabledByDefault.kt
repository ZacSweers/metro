// ENABLE_SWITCHING_PROVIDERS: true
// ENABLE_SUSPEND_PROVIDERS
// WITH_COROUTINES
// CHECK_BYTECODE_TEXT
// FILE: Graph.kt

@Inject @SingleIn(AppScope::class) class Host
@Inject @SingleIn(AppScope::class) class Endpoint(val host: Host)
@Inject @SingleIn(AppScope::class) class Client(val endpoint: Endpoint)
@Inject @SingleIn(AppScope::class) class Service(val client: Client)
@Inject @SingleIn(AppScope::class) class Repository(val service: Service)
@Inject @SingleIn(AppScope::class) class Store(val repository: Repository)
@Inject @SingleIn(AppScope::class) class Session(val store: Store)
@Inject @SingleIn(AppScope::class) class Account(val session: Session)

class Token(val account: Account)
@Inject @SingleIn(AppScope::class) class Profile(val token: Token)
@Inject @SingleIn(AppScope::class) class User(val profile: Profile)
@Inject @SingleIn(AppScope::class) class State(val user: User)
@Inject @SingleIn(AppScope::class) class Model(val state: State)
@Inject @SingleIn(AppScope::class) class Presenter(val model: Model)
@Inject @SingleIn(AppScope::class) class Screen(val presenter: Presenter)
@Inject @SingleIn(AppScope::class) class Router(val screen: Screen)

@DependencyGraph(AppScope::class)
interface AppGraph {
  val account: Account
  suspend fun router(): Router

  @Provides @SingleIn(AppScope::class)
  suspend fun provideToken(account: Account): Token = Token(account)
}

// FILE: Test.kt

fun box(): String = runBlocking {
  val graph = createGraph<AppGraph>()
  val router = graph.router()
  assertSame(router, graph.router())
  assertSame(graph.account, router.screen.presenter.model.state.user.profile.token.account)
  "OK"
}

// @AppGraph$Impl.class:
// 1 NEW AppGraph\$Impl\$SwitchingProvider
// 1 NEW AppGraph\$Impl\$SwitchingSuspendProvider
// 8 INVOKE.*internal/DoubleCheck(\$Companion)?\.switchingProvider
// 8 INVOKE.*internal/SuspendDoubleCheck(\$Companion)?\.switchingProvider
// 0 NEW dev/zacsweers/metro/internal/IndexedBindingCache
// 0 NEW dev/zacsweers/metro/internal/SuspendIndexedBindingCache
