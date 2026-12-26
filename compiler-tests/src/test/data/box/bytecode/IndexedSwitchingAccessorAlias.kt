// ENABLE_SWITCHING_PROVIDERS: true
// INDEXED_BINDING_CACHE: ALL
// CHECK_BYTECODE_TEXT
// FILE: Graph.kt

interface Api
@Inject @SingleIn(AppScope::class) class Client : Api
@Inject @SingleIn(AppScope::class) class Store
@Inject @SingleIn(AppScope::class) class Logger
@Inject @SingleIn(AppScope::class) class Clock
@Inject @SingleIn(AppScope::class) class Config
@Inject @SingleIn(AppScope::class) class Session
@Inject @SingleIn(AppScope::class) class Router
@Inject @SingleIn(AppScope::class) class Account
@Inject class Screen(val client: Client, val store: Store)

@DependencyGraph(AppScope::class)
interface AppGraph {
  @Binds val Client.bindApi: Api

  val api: Api
  val screen: Screen
  val client: Provider<Client>
  val store: Provider<Store>
  val logger: Provider<Logger>
  val clock: Provider<Clock>
  val config: Provider<Config>
  val session: Provider<Session>
  val router: Provider<Router>
  val account: Provider<Account>
}

// FILE: Test.kt

fun box(): String {
  val graph = createGraph<AppGraph>()
  val screen = graph.screen
  assertSame(screen.client, graph.api)
  assertSame(screen.client, graph.client())
  assertSame(screen.store, graph.store())
  assertSame(graph.api, graph.screen.client)
  return "OK"
}

// The Api getter and Screen both read Client through its provider.
// @AppGraph$Impl.class:
// 1 BIPUSH 8
// 11 INVOKEVIRTUAL dev/zacsweers/metro/internal/IndexedBindingCache\.provider
// 3 INVOKEINTERFACE dev/zacsweers/metro/Provider\.invoke
