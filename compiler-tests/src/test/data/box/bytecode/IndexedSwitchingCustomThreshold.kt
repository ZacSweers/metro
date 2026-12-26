// ENABLE_SWITCHING_PROVIDERS: true
// INDEXED_BINDING_CACHE: ALL
// INDEXED_BINDING_CACHE_THRESHOLD: 2
// CHECK_BYTECODE_TEXT
// FILE: Graph.kt

@Inject @SingleIn(AppScope::class) class Client
@Inject @SingleIn(AppScope::class) class Service(val client: Client)
@Inject @SingleIn(AppScope::class) class Store

@DependencyGraph(AppScope::class)
interface AppGraph {
  val client: Lazy<Client>
  val service: Service
  val store: Store
}

// FILE: Test.kt

fun box(): String {
  val graph = createGraph<AppGraph>()
  assertSame(graph.service.client, graph.client.value)
  assertSame(graph.store, graph.store)
  return "OK"
}

// The two values reach the threshold. Client keeps its provider field.
// @AppGraph$Impl.class:
// 2 INVOKEVIRTUAL dev/zacsweers/metro/internal/IndexedBindingCache\.get
// 0 INVOKEVIRTUAL dev/zacsweers/metro/internal/IndexedBindingCache\.provider
// 1 final Ldev/zacsweers/metro/Provider;
