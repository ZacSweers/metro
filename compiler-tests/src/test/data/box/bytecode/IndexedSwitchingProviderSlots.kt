// ENABLE_SWITCHING_PROVIDERS: true
// INDEXED_BINDING_CACHE: ALL
// INDEXED_BINDING_CACHE_THRESHOLD: 2
// CHECK_BYTECODE_TEXT
// FILE: Graph.kt

interface Server
@Inject @SingleIn(AppScope::class) class Host : Server
@Inject @SingleIn(AppScope::class) class Endpoint(val host: Host)
@Inject @SingleIn(AppScope::class) class Client(val endpoint: Endpoint)
@Inject @SingleIn(AppScope::class) class Service(val client: Client)

@DependencyGraph(AppScope::class)
interface AppGraph {
  @Binds val Host.bind: Server
  val server: Server
  val host: Provider<Host>
  val endpoint: Lazy<Endpoint>
  val service: Service
}

// FILE: Test.kt

fun box(): String {
  val graph = createGraph<AppGraph>()
  val lazy = graph.endpoint
  assertFalse(lazy.isInitialized())
  val service = graph.service
  assertTrue(lazy.isInitialized())
  assertSame(lazy.value, service.client.endpoint)
  assertSame(graph.host(), lazy.value.host)
  assertSame(graph.server, graph.host())
  assertSame(graph.host, graph.host)
  assertSame(service, graph.service)
  return "OK"
}

// The graph and its switch share two provider slots and two value slots.
// @AppGraph$Impl.class:
// 1 NEW dev/zacsweers/metro/internal/IndexedBindingCache
// 0 final Ldev/zacsweers/metro/Provider;
// 3 INVOKEVIRTUAL dev/zacsweers/metro/internal/IndexedBindingCache\.provider
// 1 INVOKEINTERFACE dev/zacsweers/metro/Provider\.invoke
// 1 INVOKEVIRTUAL dev/zacsweers/metro/internal/IndexedBindingCache\.get\b
// 0 INVOKE.*\.switchingProvider
// @AppGraph$Impl$SwitchingProvider.class:
// 2 INVOKEVIRTUAL dev/zacsweers/metro/internal/IndexedBindingCache\.provider
// 1 INVOKEVIRTUAL dev/zacsweers/metro/internal/IndexedBindingCache\.get\b
