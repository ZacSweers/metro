// TEST_SWITCHING_PROVIDER_MODES
// INDEXED_BINDING_CACHE_THRESHOLD: 2
// MODULE: bindings
// FILE: Bindings.kt

@Inject @SingleIn(AppScope::class) class Session
@Inject @SingleIn(AppScope::class) class Account(val session: Session)

// MODULE: main(bindings)
// FILE: Graph.kt

@DependencyGraph(AppScope::class)
interface AppGraph {
  val account: Account
  val accounts: Map<String, Lazy<Account>>
  val accountsProvider: Provider<Map<String, Lazy<Account>>>

  @Provides @SingleIn(AppScope::class)
  fun accounts(account: Account): Map<String, Lazy<Account>> = mapOf("main" to lazy { account })
}

fun box(): String {
  val graph = createGraph<AppGraph>()
  val accounts = graph.accountsProvider()
  assertSame(accounts, graph.accounts)
  val account = accounts.getValue("main")
  assertFalse(account.isInitialized())
  assertSame(graph.account, account.value)
  return "OK"
}
