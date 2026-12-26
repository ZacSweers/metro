// ENABLE_SWITCHING_PROVIDERS: true
// INDEXED_BINDING_CACHE: ALL
// INDEXED_BINDING_CACHE_THRESHOLD: 1
// ENABLE_SUSPEND_PROVIDERS
// WITH_COROUTINES
// CHECK_BYTECODE_TEXT
// FILE: Graph.kt

@Inject @SingleIn(AppScope::class) class Client
class Token

@DependencyGraph(AppScope::class)
interface AppGraph {
  val client: Client
  val token: SuspendLazy<Token>

  @Provides @SingleIn(AppScope::class) suspend fun provideToken(): Token = Token()
}

// FILE: Test.kt

fun box(): String = runBlocking {
  val graph = createGraph<AppGraph>()
  assertSame(graph.client, graph.client)
  assertSame(graph.token.await(), graph.token.await())
  "OK"
}

// Each switch needs a dispatcher even though it has only one binding.
// @AppGraph$Impl.class:
// 1 INVOKEVIRTUAL dev/zacsweers/metro/internal/IndexedBindingCache\.get
// 1 INVOKEVIRTUAL dev/zacsweers/metro/internal/SuspendIndexedBindingCache\.provider
