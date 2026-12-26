// METRO_JVM_ONLY
// ENABLE_DAGGER_INTEROP
// ENABLE_SWITCHING_PROVIDERS: true
// INDEXED_BINDING_CACHE: ALL
// CHECK_BYTECODE_TEXT
// FILE: Graph.kt

@Inject @SingleIn(AppScope::class) class Client
@Inject @SingleIn(AppScope::class) class Service
@Inject @SingleIn(AppScope::class) class Store
@Inject @SingleIn(AppScope::class) class Logger
@Inject @SingleIn(AppScope::class) class Clock
@Inject @SingleIn(AppScope::class) class Config
@Inject @SingleIn(AppScope::class) class Session
@Inject @SingleIn(AppScope::class) class Router
@Inject @SingleIn(AppScope::class) class Account

@DependencyGraph(AppScope::class)
interface AppGraph {
  val client: javax.inject.Provider<Client>
  val service: Provider<Lazy<Service>>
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
  assertSame(graph.client, graph.client)
  assertSame(graph.client.get(), graph.client.get())
  assertSame(graph.service, graph.service)
  val service = graph.service()
  assertFalse(service.isInitialized())
  assertSame(service.value, graph.service().value)
  return "OK"
}

// Both adapters read their providers during graph construction. Only seven providers can wait.
// @AppGraph$Impl.class:
// 0 NEW dev/zacsweers/metro/internal/IndexedBindingCache
// 9 INVOKE(STATIC|VIRTUAL) dev/zacsweers/metro/internal/DoubleCheck(\$Companion)?\.switchingProvider
