// ENABLE_SWITCHING_PROVIDERS: true
// INDEXED_BINDING_CACHE: VALUE_ONLY
// CHECK_BYTECODE_TEXT
// FILE: Graph.kt

@Inject @SingleIn(AppScope::class) class Account
@Inject @SingleIn(AppScope::class) class Endpoint
@Inject @SingleIn(AppScope::class) class Client(val endpoint: Endpoint)
@Inject @SingleIn(AppScope::class) class Service(val client: Client)
@Inject @SingleIn(AppScope::class) class Repository(val service: Service)
@Inject @SingleIn(AppScope::class) class Store(val repository: Repository)
@Inject @SingleIn(AppScope::class) class Model(val store: Store)
@Inject @SingleIn(AppScope::class) class State(val model: Model)
class Screen(val state: State, val account: Provider<Account>)

@DependencyGraph(AppScope::class)
interface AppGraph {
  val state: State
  val screen: Screen
  val account: Account

  @Provides @SingleIn(AppScope::class)
  fun screen(state: State, account: Provider<Account>): Screen = Screen(state, account)
}

// FILE: Test.kt

fun box(): String {
  val graph = createGraph<AppGraph>()
  assertSame(graph.screen, graph.screen)
  assertSame(graph.state, graph.screen.state)
  assertSame(graph.account, graph.screen.account())
  return "OK"
}

// @AppGraph$Impl.class:
// 1 NEW dev/zacsweers/metro/internal/IndexedBindingCache
// 1 INVOKE.*\.switchingProvider
