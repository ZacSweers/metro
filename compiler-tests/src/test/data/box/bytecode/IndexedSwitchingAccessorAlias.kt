// ENABLE_SWITCHING_PROVIDERS: true
// INDEXED_BINDING_CACHE: ALL
// INDEXED_BINDING_CACHE_THRESHOLD: 2
// CHECK_BYTECODE_TEXT
// FILE: Graph.kt

interface Api
@Inject @SingleIn(AppScope::class) class Client : Api
@Inject @SingleIn(AppScope::class) class Store
@Inject class Screen(val client: Client, val store: Store)

@DependencyGraph(AppScope::class)
interface AppGraph {
  @Binds val Client.bindApi: Api

  val api: Api
  val screen: Screen
  val client: Provider<Client>
  val store: Provider<Store>
}

// FILE: Test.kt

fun box(): String {
  val graph = createGraph<AppGraph>()
  val screen = graph.screen
  assertSame(screen.client, graph.api)
  assertSame(screen.client, graph.client())
  assertSame(screen.store, graph.store())
  assertSame(graph.api, graph.screen.client)
  return "OK"
}

// The Api getter and Screen both read Client through its provider.
// @AppGraph$Impl.class:
// 5 INVOKEVIRTUAL dev/zacsweers/metro/internal/IndexedBindingCache\.provider
// 3 INVOKEINTERFACE dev/zacsweers/metro/Provider\.invoke
