// ENABLE_SWITCHING_PROVIDERS: true
// INDEXED_BINDING_CACHE: VALUE_ONLY
// INDEXED_BINDING_CACHE_THRESHOLD: 1
// CHECK_BYTECODE_TEXT
// FILE: Graph.kt

@Inject class Client
@Inject @SingleIn(AppScope::class) class Service(val client: Client)

@DependencyGraph(AppScope::class)
interface AppGraph {
  val client: Provider<Client>
  val service: Service
}

// FILE: Test.kt

fun box(): String {
  val graph = createGraph<AppGraph>()
  assertSame(graph.client, graph.client)
  assertSame(graph.service, graph.service)
  assertNotSame(graph.service.client, graph.client())
  return "OK"
}

// Only Service gets a slot. Client keeps its unscoped provider field.
// @AppGraph$Impl.class:
// 1 final Ldev/zacsweers/metro/Provider;
// 1 INVOKEVIRTUAL dev/zacsweers/metro/internal/IndexedBindingCache\.get
