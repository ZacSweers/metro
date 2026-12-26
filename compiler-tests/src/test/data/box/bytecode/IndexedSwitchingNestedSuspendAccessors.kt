// ENABLE_SWITCHING_PROVIDERS: true
// INDEXED_BINDING_CACHE: ALL
// INDEXED_BINDING_CACHE_THRESHOLD: 2
// ENABLE_SUSPEND_PROVIDERS
// WITH_COROUTINES
// CHECK_BYTECODE_TEXT
// FILE: Graph.kt

class Token
@Inject @SingleIn(AppScope::class) class Client(val token: Token)
@Inject @SingleIn(AppScope::class) class Config
@Inject @SingleIn(AppScope::class) class Logger

@DependencyGraph(AppScope::class)
interface AppGraph {
  @Provides @SingleIn(AppScope::class) suspend fun provideToken(): Token = Token()

  val token: () -> suspend () -> Token
  val client: () -> SuspendLazy<Client>
  val config: () -> suspend () -> Config
  val logger: () -> Logger
}

// FILE: Test.kt

fun box(): String = runBlocking {
  val graph = createGraph<AppGraph>()
  val client = graph.client()
  assertFalse(client.isInitialized())
  assertSame(graph.token()(), client.await().token)
  assertSame(client.await(), graph.client().await())
  assertSame(graph.config, graph.config)
  assertSame(graph.config()(), graph.config()())
  assertSame(graph.logger(), graph.logger())
  "OK"
}

// Token and Client use suspend providers. Only Config needs an adapter at startup.
// @AppGraph$Impl.class:
// 1 NEW dev/zacsweers/metro/internal/SuspendIndexedBindingCache
// 2 INVOKEVIRTUAL dev/zacsweers/metro/internal/SuspendIndexedBindingCache\.provider
// 0 NEW dev/zacsweers/metro/internal/IndexedBindingCache
