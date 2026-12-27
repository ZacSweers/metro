// ENABLE_SWITCHING_PROVIDERS: false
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
// 8 final Ldev/zacsweers/metro/internal/DoubleCheck;
// 0 NEW AppGraph\$Impl\$SwitchingProvider
// 0 NEW dev/zacsweers/metro/internal/IndexedBindingCache
