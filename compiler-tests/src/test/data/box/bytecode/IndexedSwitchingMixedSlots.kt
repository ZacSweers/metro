// ENABLE_SWITCHING_PROVIDERS: true
// INDEXED_BINDING_CACHE: ALL
// CHECK_BYTECODE_TEXT
// FILE: Graph.kt

@Inject @SingleIn(AppScope::class) class Client
@Inject @SingleIn(AppScope::class) class Store
@Inject @SingleIn(AppScope::class) class Logger
@Inject @SingleIn(AppScope::class) class Clock
@Inject @SingleIn(AppScope::class) class Config
@Inject @SingleIn(AppScope::class) class Database
@Inject @SingleIn(AppScope::class) class Session
@Inject @SingleIn(AppScope::class) class Router
@Inject @SingleIn(AppScope::class) class Screen

@DependencyGraph(AppScope::class)
interface AppGraph {
  val clientProvider: Provider<Client>
  val storeProvider: Provider<Store>
  val logger: Provider<Logger>
  val clock: Provider<Clock>
  val config: Provider<Config>
  val database: Provider<Database>
  val session: Provider<Session>
  val router: Provider<Router>
  val client: Client
  val store: Store
  val screen: Screen
}

// FILE: Test.kt

fun box(): String {
  val graph = createGraph<AppGraph>()
  val client = graph.client
  val store = graph.storeProvider()
  assertSame(client, graph.clientProvider())
  assertSame(store, graph.store)
  assertSame(client, graph.client)
  assertSame(store, graph.storeProvider())
  assertSame(graph.screen, graph.screen)
  return "OK"
}

// Eight providers share the cache. Screen keeps its own field at dispatch ID 8.
// @AppGraph$Impl.class:
// 2 BIPUSH 8
// 1 INVOKE.*\.switchingProvider
// 10 INVOKEVIRTUAL dev/zacsweers/metro/internal/IndexedBindingCache\.provider
// 3 INVOKEINTERFACE dev/zacsweers/metro/Provider\.invoke
