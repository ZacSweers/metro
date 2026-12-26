// ENABLE_SWITCHING_PROVIDERS: true
// INDEXED_BINDING_CACHE: ALL
// INDEXED_BINDING_CACHE_THRESHOLD: 2
// STATEMENTS_PER_INIT_FUN: 1
// ENABLE_SUSPEND_PROVIDERS
// WITH_COROUTINES
// CHECK_BYTECODE_TEXT
// FILE: Graph.kt

import kotlinx.coroutines.yield

class Token
class Login
class Client
var calls = 0

@DependencyGraph(AppScope::class)
interface AppGraph {
  val token: suspend () -> Token?
  val lazyToken: SuspendLazy<Token?>
  val login: suspend () -> Login
  suspend fun client(): Client

  @Provides suspend fun provideToken(): Token? {
    yield()
    calls++
    return if (calls % 2 == 0) {
      Token()
    } else {
      null
    }
  }

  @Provides suspend fun provideLogin(): Login = Login()
  @Provides @SingleIn(AppScope::class) suspend fun provideClient(): Client = Client()
}

// FILE: Test.kt

fun box(): String = runBlocking {
  calls = 0
  val graph = createGraph<AppGraph>()
  val first = graph.lazyToken
  val second = graph.lazyToken
  assertNull(first.await())
  assertFalse(second.isInitialized())
  assertNotNull(second.await())
  assertNull(first.await())
  assertNull(graph.token())
  assertNotNull(graph.token())
  assertEquals(4, calls)
  assertNotSame(graph.login(), graph.login())
  assertSame(graph.client(), graph.client())
  "OK"
}

// Only Client is scoped, so all three providers keep their fields.
// @AppGraph$Impl.class:
// 3 PUTFIELD .* : Ldev/zacsweers/metro/SuspendProvider;
// 0 NEW dev/zacsweers/metro/internal/SuspendIndexedBindingCache
