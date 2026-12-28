// ENABLE_SWITCHING_PROVIDERS: true
// INDEXED_BINDING_CACHE: ALL
// INDEXED_BINDING_CACHE_THRESHOLD: 3
// ENABLE_SUSPEND_PROVIDERS
// WITH_COROUTINES
// CHECK_BYTECODE_TEXT
// FILE: Graph.kt

class Token
@Inject @SingleIn(AppScope::class) class Client(val token: Token)
@Inject @SingleIn(AppScope::class) class Service(val client: Client)

@DependencyGraph(AppScope::class)
interface AppGraph {
  @Provides @SingleIn(AppScope::class) suspend fun provideToken(): Token = Token()

  val token: SuspendLazy<Token>
  val client: suspend () -> Client
  val service: suspend () -> Service
  suspend fun clientValue(): Client
}

// FILE: Test.kt

fun box(): String = runBlocking {
  val graph = createGraph<AppGraph>()
  val fromService = graph.service().client
  assertSame(fromService, graph.clientValue())
  assertSame(fromService, graph.client())
  assertSame(fromService.token, graph.token.await())
  "OK"
}

// The graph and Service both read Client through its suspend provider.
// @AppGraph$Impl.class:
// 4 INVOKEVIRTUAL dev/zacsweers/metro/internal/SuspendIndexedBindingCache\.provider
// 1 INVOKEINTERFACE dev/zacsweers/metro/SuspendProvider\.invoke
// @AppGraph$Impl$SwitchingSuspendProvider.class:
// 2 INVOKEVIRTUAL dev/zacsweers/metro/internal/SuspendIndexedBindingCache\.provider
// 2 INVOKEINTERFACE dev/zacsweers/metro/SuspendProvider\.invoke
