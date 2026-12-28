// ENABLE_SWITCHING_PROVIDERS: false
// INDEXED_BINDING_CACHE: ALL
// INDEXED_BINDING_CACHE_THRESHOLD: 2
// CHECK_BYTECODE_TEXT
// FILE: Graph.kt

@Inject @SingleIn(AppScope::class) class Session
@Inject @SingleIn(AppScope::class) class Account(val session: Session)

@DependencyGraph(AppScope::class)
interface AppGraph {
  val account: Account
}

// FILE: Test.kt

fun box(): String {
  val graph = createGraph<AppGraph>()
  assertSame(graph.account, graph.account)
  return "OK"
}

// @AppGraph$Impl.class:
// 2 final Ldev/zacsweers/metro/Provider;
// 0 NEW AppGraph\$Impl\$SwitchingProvider
// 0 NEW dev/zacsweers/metro/internal/IndexedBindingCache
