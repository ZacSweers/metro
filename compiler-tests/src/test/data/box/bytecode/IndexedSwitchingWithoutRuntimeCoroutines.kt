// ENABLE_SWITCHING_PROVIDERS: true
// INDEXED_BINDING_CACHE: ALL
// INDEXED_BINDING_CACHE_THRESHOLD: 1
// ENABLE_SUSPEND_PROVIDERS
// WITHOUT_RUNTIME_COROUTINES
// WITH_COROUTINES
// CHECK_BYTECODE_TEXT
// FILE: Graph.kt

@Inject class Client
class Token

@DependencyGraph
interface AppGraph {
  val client: Lazy<Client>
  val token: suspend () -> Token

  @Provides suspend fun provideToken(): Token = Token()
}

// FILE: Test.kt

fun box(): String = runBlocking {
  val graph = createGraph<AppGraph>()
  assertNotSame(graph.token(), graph.token())
  assertNotSame(graph.client.value, graph.client.value)
  "OK"
}

// Unscoped suspend providers only need the core runtime, even at a threshold of one.
// @AppGraph$Impl.class:
// 0 dev/zacsweers/metro/internal/IndexedBindingCache
// 0 dev/zacsweers/metro/internal/SuspendIndexedBindingCache
// 1 NEW AppGraph\$Impl\$SwitchingSuspendProvider
