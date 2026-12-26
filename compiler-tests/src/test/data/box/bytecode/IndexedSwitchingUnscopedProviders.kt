// ENABLE_SWITCHING_PROVIDERS: true
// INDEXED_BINDING_CACHE: ALL
// INDEXED_BINDING_CACHE_THRESHOLD: 2
// ENABLE_SUSPEND_PROVIDERS
// WITH_COROUTINES
// CHECK_BYTECODE_TEXT
// FILE: Graph.kt

import kotlinx.coroutines.yield

@Inject class Client
@Inject class Request(val client: Client, val provider: Provider<Client>)
class Token
@Inject class Session(val token: Token, val provider: SuspendProvider<Token>)

@DependencyGraph
interface AppGraph {
  val client: Provider<Client>
  val request: Provider<Request>
  val token: SuspendProvider<Token>
  val session: SuspendProvider<Session>

  @Provides suspend fun provideToken(): Token {
    yield()
    return Token()
  }
}

// FILE: Test.kt

fun box(): String = runBlocking {
  val graph = createGraph<AppGraph>()
  val request = graph.request()
  assertSame(request.provider, graph.client)
  assertSame(graph.request, graph.request)
  assertNotSame(request.client, request.provider())
  assertNotSame(request, graph.request())

  val session = graph.session()
  assertSame(session.provider, graph.token)
  assertSame(graph.session, graph.session)
  assertNotSame(session.token, session.provider())
  assertNotSame(session, graph.session())
  "OK"
}

// Each switch has two bindings, but neither has a scoped binding.
// @AppGraph$Impl.class:
// 2 final Ldev/zacsweers/metro/Provider;
// 2 final Ldev/zacsweers/metro/SuspendProvider;
// 0 NEW dev/zacsweers/metro/internal/IndexedBindingCache
// 0 NEW dev/zacsweers/metro/internal/SuspendIndexedBindingCache
