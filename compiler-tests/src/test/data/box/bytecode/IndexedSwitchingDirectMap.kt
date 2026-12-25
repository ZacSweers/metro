// ENABLE_SWITCHING_PROVIDERS: true
// INDEXED_BINDING_CACHE: VALUE_ONLY
// CHECK_BYTECODE_TEXT
// FILE: Graph.kt

@Inject @SingleIn(AppScope::class) class Endpoint
@Inject @SingleIn(AppScope::class) class Client(val endpoint: Endpoint)
@Inject @SingleIn(AppScope::class) class Service(val client: Client)
@Inject @SingleIn(AppScope::class) class Repository(val service: Service)
@Inject @SingleIn(AppScope::class) class Store(val repository: Repository)
@Inject @SingleIn(AppScope::class) class Session(val store: Store)
@Inject @SingleIn(AppScope::class) class Account(val session: Session)

@DependencyGraph(AppScope::class)
interface AppGraph {
  val account: Account
  val accounts: Map<String, Lazy<Account>>

  @Provides @SingleIn(AppScope::class)
  fun accounts(account: Account): Map<String, Lazy<Account>> = mapOf("main" to lazy { account })
}

// FILE: Test.kt

fun box(): String {
  val graph = createGraph<AppGraph>()
  val accounts = graph.accounts
  assertSame(accounts, graph.accounts)
  val account = accounts.getValue("main")
  assertFalse(account.isInitialized())
  assertSame(graph.account, account.value)
  return "OK"
}

// The map and its Account argument can share a cache even though the entries are lazy.
// @AppGraph$Impl.class:
// 1 NEW dev/zacsweers/metro/internal/IndexedBindingCache
// 0 INVOKE.*\.switchingProvider
