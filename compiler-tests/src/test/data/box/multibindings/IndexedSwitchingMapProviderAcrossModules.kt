// TEST_SWITCHING_PROVIDER_MODES
// EXPECT_MIXED_INDEXED_SLOTS
// INDEXED_BINDING_CACHE_THRESHOLD: 1
// MODULE: bindings
// FILE: Bindings.kt

@Inject @SingleIn(AppScope::class) class Account

@BindingContainer
object Accounts {
  @Provides @SingleIn(AppScope::class)
  fun accounts(account: Account): Map<String, Lazy<Account>> = mapOf("main" to lazy { account })
}

// MODULE: main(bindings)
// FILE: Graph.kt

@DependencyGraph(AppScope::class, bindingContainers = [Accounts::class])
interface AppGraph {
  val account: Account
  val accounts: Map<String, Lazy<Account>>
  val deferred: Lazy<Map<String, Lazy<Account>>>
}

fun box(): String {
  val graph = createGraph<AppGraph>()
  val deferred = graph.deferred
  assertFalse(deferred.isInitialized())
  val accounts = graph.accounts
  assertTrue(deferred.isInitialized())
  assertSame(accounts, deferred.value)

  val main = accounts.getValue("main")
  assertFalse(main.isInitialized())
  assertSame(graph.account, main.value)
  return "OK"
}
