// ENABLE_SWITCHING_PROVIDERS: true
// INDEXED_BINDING_CACHE: ALL
// INDEXED_BINDING_CACHE_THRESHOLD: 1
// ENABLE_SUSPEND_PROVIDERS
// WITH_COROUTINES
// CHECK_BYTECODE_TEXT
// FILE: Graph.kt

class Token
@Inject class Client(val token: Token)

@DependencyGraph(AppScope::class)
interface AppGraph {
  suspend fun token(): Token
  val client: suspend () -> Client

  @Provides @SingleIn(AppScope::class) suspend fun provideToken(): Token = Token()
}

// FILE: Test.kt

fun box(): String = runBlocking {
  val graph = createGraph<AppGraph>()
  val first = graph.client()
  val second = graph.client()
  assertNotSame(first, second)
  assertSame(first.token, second.token)
  assertSame(first.token, graph.token())
  "OK"
}

// The unscoped case reads Token through the same value slot as the graph accessor.
// @AppGraph$Impl.class:
// 1 INVOKEVIRTUAL dev/zacsweers/metro/internal/SuspendIndexedBindingCache\.get
// 1 final Ldev/zacsweers/metro/SuspendProvider;
// @AppGraph$Impl$SwitchingSuspendProvider.class:
// 1 INVOKEVIRTUAL dev/zacsweers/metro/internal/SuspendIndexedBindingCache\.get
