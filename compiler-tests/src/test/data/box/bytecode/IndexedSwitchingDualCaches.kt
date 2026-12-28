// ENABLE_SWITCHING_PROVIDERS: true
// INDEXED_BINDING_CACHE: ALL
// INDEXED_BINDING_CACHE_THRESHOLD: 2
// ENABLE_SUSPEND_PROVIDERS
// WITH_COROUTINES
// STATEMENTS_PER_INIT_FUN: 4
// CHECK_BYTECODE_TEXT
// FILE: Graph.kt

@Inject @SingleIn(AppScope::class) class Session
@Inject @SingleIn(AppScope::class) class Account(val session: Session)

class Token(val account: Account)
@Inject @SingleIn(AppScope::class) class Router(val token: Token)
@Inject class Request(val router: Router)

@DependencyGraph(AppScope::class)
interface AppGraph {
  val account: Account
  val request: SuspendProvider<Request>
  suspend fun router(): Router

  @Provides @SingleIn(AppScope::class)
  suspend fun provideToken(account: Account): Token = Token(account)
}

// FILE: Test.kt

fun box(): String = runBlocking {
  val graph = createGraph<AppGraph>()
  val request = graph.request()
  assertNotSame(request, graph.request())
  assertSame(request.router, graph.router())
  assertSame(graph.account, request.router.token.account)
  "OK"
}

// The unscoped request keeps its provider field alongside two caches and two dispatchers.
// @AppGraph$Impl.class:
// 1 NEW AppGraph\$Impl\$SwitchingProvider
// 1 NEW AppGraph\$Impl\$SwitchingSuspendProvider
// 1 NEW dev/zacsweers/metro/internal/IndexedBindingCache
// 1 NEW dev/zacsweers/metro/internal/SuspendIndexedBindingCache
// 1 PUTFIELD .* : Ldev/zacsweers/metro/SuspendProvider;
// 1 INVOKE.*AppGraph\$Impl\.init2 \(\)V
