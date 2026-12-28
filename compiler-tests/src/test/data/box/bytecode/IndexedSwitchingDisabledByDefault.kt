// ENABLE_SWITCHING_PROVIDERS: true
// INDEXED_BINDING_CACHE_THRESHOLD: 2
// ENABLE_SUSPEND_PROVIDERS
// WITH_COROUTINES
// CHECK_BYTECODE_TEXT
// FILE: Graph.kt

@Inject @SingleIn(AppScope::class) class Session
@Inject @SingleIn(AppScope::class) class Account(val session: Session)

class Token(val account: Account)
@Inject @SingleIn(AppScope::class) class Router(val token: Token)

@DependencyGraph(AppScope::class)
interface AppGraph {
  val account: Account
  suspend fun router(): Router

  @Provides @SingleIn(AppScope::class)
  suspend fun provideToken(account: Account): Token = Token(account)
}

// FILE: Test.kt

fun box(): String = runBlocking {
  val graph = createGraph<AppGraph>()
  val router = graph.router()
  assertSame(router, graph.router())
  assertSame(graph.account, router.token.account)
  "OK"
}

// @AppGraph$Impl.class:
// 2 final Ldev/zacsweers/metro/Provider;
// 2 final Ldev/zacsweers/metro/SuspendProvider;
// 1 NEW AppGraph\$Impl\$SwitchingProvider
// 1 NEW AppGraph\$Impl\$SwitchingSuspendProvider
// 2 INVOKE.*internal/DoubleCheck(\$Companion)?\.switchingProvider
// 2 INVOKE.*internal/SuspendDoubleCheck(\$Companion)?\.switchingProvider
// 0 NEW dev/zacsweers/metro/internal/IndexedBindingCache
// 0 NEW dev/zacsweers/metro/internal/SuspendIndexedBindingCache
