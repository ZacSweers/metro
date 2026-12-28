// ENABLE_SWITCHING_PROVIDERS: true
// INDEXED_BINDING_CACHE: ALL
// INDEXED_BINDING_CACHE_THRESHOLD: 2
// ENABLE_SUSPEND_PROVIDERS
// WITH_COROUTINES
// STATEMENTS_PER_INIT_FUN: 4
// CHECK_BYTECODE_TEXT
// FILE: Graph.kt

import kotlinx.coroutines.yield

@Inject @SingleIn(AppScope::class) class Session
@Inject @SingleIn(AppScope::class) class Account(val session: Session)

class Credentials
class Token
@Inject @SingleIn(AppScope::class) class Router(val token: Token?)

var calls = 0

@DependencyGraph(AppScope::class)
interface AppGraph {
  val account: Account
  suspend fun credentials(): Credentials
  suspend fun token(): Token?
  suspend fun router(): Router

  @Provides @SingleIn(AppScope::class)
  suspend fun provideCredentials(): Credentials = Credentials()

  @Provides @SingleIn(AppScope::class)
  suspend fun provideToken(account: Account, credentials: suspend () -> Credentials): Token? {
    calls++
    yield()
    check(account === this.account)
    check(credentials() === this.credentials())
    return null
  }
}

// FILE: Test.kt

fun box(): String = runBlocking {
  calls = 0
  val graph = createGraph<AppGraph>()
  val account = graph.account
  val router = graph.router()
  assertNull(router.token)
  assertNull(graph.token())
  assertEquals(1, calls)
  assertSame(account, graph.account)
  assertSame(router, graph.router())
  "OK"
}

// Credentials keeps its provider field. Two caches and two dispatchers bring the total to five.
// @AppGraph$Impl.class:
// 1 NEW dev/zacsweers/metro/internal/IndexedBindingCache
// 1 NEW dev/zacsweers/metro/internal/SuspendIndexedBindingCache
// 1 INVOKE.*SuspendDoubleCheck(\$Companion)?\.switchingProvider
// 1 INVOKE.*AppGraph\$Impl\.init2 \(\)V
