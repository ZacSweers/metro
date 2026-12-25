// ENABLE_SWITCHING_PROVIDERS: true
// MODULE: bindings
// FILE: Bindings.kt

@Inject @SingleIn(AppScope::class) class Client
@Inject @SingleIn(AppScope::class) class Clock
@Inject @SingleIn(AppScope::class) class Logger
@Inject @SingleIn(AppScope::class) class Config
@Inject @SingleIn(AppScope::class) class Host
@Inject @SingleIn(AppScope::class) class Endpoint
@Inject @SingleIn(AppScope::class) class Database
@Inject @SingleIn(AppScope::class) class Cache

@Inject @SingleIn(AppScope::class) class Service(val client: Client)
@Inject @SingleIn(AppScope::class) class Store
@Inject @SingleIn(AppScope::class) class Session
@Inject @SingleIn(AppScope::class) class Account
@Inject @SingleIn(AppScope::class) class Profile
@Inject @SingleIn(AppScope::class) class Screen
@Inject @SingleIn(AppScope::class) class Router
@Inject @SingleIn(AppScope::class) class App

// Both groups reach the threshold. Client also has a direct reader in Service.
interface Services {
  val client: Lazy<Client>
  val clock: Lazy<Clock>
  val logger: Lazy<Logger>
  val config: Lazy<Config>
  val host: Lazy<Host>
  val endpoint: Lazy<Endpoint>
  val database: Lazy<Database>
  val cache: Lazy<Cache>

  val service: Service
  val store: Store
  val session: Session
  val account: Account
  val profile: Profile
  val screen: Screen
  val router: Router
  val app: App
}

fun checkServices(graph: Services) {
  val client = graph.client
  assertFalse(client.isInitialized())
  val service = graph.service
  assertTrue(client.isInitialized())
  assertSame(client.value, service.client)
  assertSame(service, graph.service)
  assertSame(graph.store, graph.store)
  assertSame(graph.cache.value, graph.cache.value)
}

// MODULE: none(bindings)
// INDEXED_BINDING_CACHE: NONE
// CHECK_BYTECODE_TEXT
// FILE: None.kt

@DependencyGraph(AppScope::class)
interface NoneGraph : Services

// @NoneGraph$Impl.class:
// 16 final Ldev/zacsweers/metro/Provider;
// 0 NEW dev/zacsweers/metro/internal/IndexedBindingCache

// MODULE: values(bindings)
// INDEXED_BINDING_CACHE: VALUE_ONLY
// CHECK_BYTECODE_TEXT
// FILE: Values.kt

@DependencyGraph(AppScope::class)
interface ValuesGraph : Services

// @ValuesGraph$Impl.class:
// 8 final Ldev/zacsweers/metro/Provider;
// 1 NEW dev/zacsweers/metro/internal/IndexedBindingCache
// 8 INVOKEVIRTUAL dev/zacsweers/metro/internal/IndexedBindingCache\.get
// 0 INVOKEVIRTUAL dev/zacsweers/metro/internal/IndexedBindingCache\.provider

// MODULE: main(bindings, none, values)
// INDEXED_BINDING_CACHE: ALL
// CHECK_BYTECODE_TEXT
// FILE: All.kt

@DependencyGraph(AppScope::class)
interface AllGraph : Services

// @AllGraph$Impl.class:
// 0 final Ldev/zacsweers/metro/Provider;
// 1 NEW dev/zacsweers/metro/internal/IndexedBindingCache
// 8 INVOKEVIRTUAL dev/zacsweers/metro/internal/IndexedBindingCache\.get
// 8 INVOKEVIRTUAL dev/zacsweers/metro/internal/IndexedBindingCache\.provider

// FILE: Test.kt

fun box(): String {
  checkServices(createGraph<NoneGraph>())
  checkServices(createGraph<ValuesGraph>())
  checkServices(createGraph<AllGraph>())
  return "OK"
}
