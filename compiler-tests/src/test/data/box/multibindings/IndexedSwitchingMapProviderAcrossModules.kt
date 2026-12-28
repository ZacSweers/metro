// TEST_SWITCHING_PROVIDER_MODES
// EXPECT_MIXED_INDEXED_SLOTS
// INDEXED_BINDING_CACHE_THRESHOLD: 1
// MODULE: bindings
// FILE: Bindings.kt

class Account

@BindingContainer
object Accounts {
  @Provides @SingleIn(AppScope::class)
  fun byName(): Map<String, Lazy<Account>> = mapOf("main" to lazy { Account() })

  @Provides @SingleIn(AppScope::class)
  fun byId(byName: Map<String, Lazy<Account>>): Map<Int, Lazy<Account>> =
    mapOf(1 to byName.getValue("main"))
}

// MODULE: main(bindings)
// FILE: Graph.kt

@DependencyGraph(AppScope::class, bindingContainers = [Accounts::class])
interface AppGraph {
  val byName: Map<String, Lazy<Account>>
  val byId: Map<Int, Lazy<Account>>
  val deferred: Lazy<Map<Int, Lazy<Account>>>
}

fun box(): String {
  val graph = createGraph<AppGraph>()
  val deferred = graph.deferred
  assertFalse(deferred.isInitialized())
  val accounts = graph.byId
  assertTrue(deferred.isInitialized())
  assertSame(accounts, deferred.value)

  val main = accounts.getValue(1)
  assertFalse(main.isInitialized())
  assertSame(graph.byName.getValue("main"), main)
  return "OK"
}
