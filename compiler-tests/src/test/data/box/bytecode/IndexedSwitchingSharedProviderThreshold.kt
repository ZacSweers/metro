// ENABLE_SWITCHING_PROVIDERS: true
// INDEXED_BINDING_CACHE: ALL
// INDEXED_BINDING_CACHE_THRESHOLD: 2
// CHECK_BYTECODE_TEXT
// FILE: Graph.kt

@Inject @SingleIn(AppScope::class) class Client
@Inject class Request(val client: Client)

@DependencyGraph(AppScope::class)
interface AppGraph {
  val client: Lazy<Client>
  val request: () -> Request
}

// FILE: Test.kt

fun box(): String {
  val graph = createGraph<AppGraph>()
  val first = graph.request()
  val second = graph.request()
  assertNotSame(first, second)
  assertSame(first.client, second.client)
  assertSame(first.client, graph.client.value)
  return "OK"
}

// Only Client counts toward the threshold of two.
// @AppGraph$Impl.class:
// 2 final Ldev/zacsweers/metro/Provider;
// 0 NEW dev/zacsweers/metro/internal/IndexedBindingCache
