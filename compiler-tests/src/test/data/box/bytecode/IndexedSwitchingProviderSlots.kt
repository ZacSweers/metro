// ENABLE_SWITCHING_PROVIDERS: true
// INDEXED_BINDING_CACHE: ALL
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

@Inject @SingleIn(AppScope::class) class Profile(val account: Account)
@Inject @SingleIn(AppScope::class) class User(val profile: Profile)
@Inject @SingleIn(AppScope::class) class State(val user: User)
@Inject @SingleIn(AppScope::class) class Model(val state: State)
@Inject @SingleIn(AppScope::class) class Presenter(val model: Model)
@Inject @SingleIn(AppScope::class) class Screen(val presenter: Presenter)
@Inject @SingleIn(AppScope::class) class Router(val screen: Screen)
@Inject @SingleIn(AppScope::class) class App(val router: Router)

@DependencyGraph(AppScope::class)
interface AppGraph {
  val host: Provider<Host>
  val endpoint: Lazy<Endpoint>
  val client: Provider<Client>
  val service: Provider<Service>
  val repository: Provider<Repository>
  val store: Provider<Store>
  val session: Provider<Session>
  val account: Provider<Account>
  val app: App
}

// FILE: Test.kt

fun box(): String {
  val graph = createGraph<AppGraph>()
  val lazy = graph.endpoint
  assertFalse(lazy.isInitialized())
  val app = graph.app
  val account = app.router.screen.presenter.model.state.user.profile.account
  assertTrue(lazy.isInitialized())
  assertSame(account, graph.account())
  assertSame(lazy.value, graph.client().endpoint)
  assertSame(graph.host(), lazy.value.host)
  assertSame(graph.account, graph.account)
  assertSame(app, graph.app)
  return "OK"
}

// The graph and its switch share one slot per binding, including the eight providers.
// @AppGraph$Impl.class:
// 1 BIPUSH 16
// 1 NEW dev/zacsweers/metro/internal/IndexedBindingCache
// 0 final Ldev/zacsweers/metro/Provider;
// 8 INVOKEVIRTUAL dev/zacsweers/metro/internal/IndexedBindingCache\.provider
// 1 INVOKEVIRTUAL dev/zacsweers/metro/internal/IndexedBindingCache\.get\b
// 0 INVOKE.*\.switchingProvider
// @AppGraph$Impl$SwitchingProvider.class:
// 8 INVOKEVIRTUAL dev/zacsweers/metro/internal/IndexedBindingCache\.provider
// 7 INVOKEVIRTUAL dev/zacsweers/metro/internal/IndexedBindingCache\.get\b
