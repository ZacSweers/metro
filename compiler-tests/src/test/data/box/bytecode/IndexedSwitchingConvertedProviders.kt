// METRO_JVM_ONLY
// ENABLE_DAGGER_INTEROP
// ENABLE_SWITCHING_PROVIDERS: true
// INDEXED_BINDING_CACHE: ALL
// INDEXED_BINDING_CACHE_THRESHOLD: 2
// CHECK_BYTECODE_TEXT
// FILE: Graph.kt

@Inject @SingleIn(AppScope::class) class Client
@Inject @SingleIn(AppScope::class) class Service
@Inject @SingleIn(AppScope::class) class Store

@DependencyGraph(AppScope::class)
interface AppGraph {
  val client: javax.inject.Provider<Client>
  val service: Provider<Lazy<Service>>
  val store: Provider<Store>
}

// FILE: Test.kt

fun box(): String {
  val graph = createGraph<AppGraph>()
  assertSame(graph.client, graph.client)
  assertSame(graph.client.get(), graph.client.get())
  assertSame(graph.service, graph.service)
  val service = graph.service()
  assertFalse(service.isInitialized())
  assertSame(service.value, graph.service().value)
  return "OK"
}

// Both adapters read their providers during graph construction. Only Store can wait.
// @AppGraph$Impl.class:
// 0 NEW dev/zacsweers/metro/internal/IndexedBindingCache
// 3 INVOKE(STATIC|VIRTUAL) dev/zacsweers/metro/internal/DoubleCheck(\$Companion)?\.switchingProvider
