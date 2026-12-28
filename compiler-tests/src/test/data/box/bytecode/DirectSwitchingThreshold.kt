// ENABLE_SWITCHING_PROVIDERS: true
// ENABLE_SUSPEND_PROVIDERS
// WITH_COROUTINES
// CHECK_BYTECODE_TEXT
// FILE: Graph.kt

@Inject @SingleIn(AppScope::class) class Client
@Inject class Request(val client: Client)
class Token(val client: Client)

@DependencyGraph(AppScope::class)
interface AppGraph {
  val client: Provider<Client>
  val request: Provider<Request>
  val token: SuspendProvider<Token>

  @Provides @SingleIn(AppScope::class)
  suspend fun provideToken(client: Client): Token = Token(client)
}

// FILE: Test.kt

fun box(): String = runBlocking {
  val graph = createGraph<AppGraph>()
  val request = graph.request()
  assertNotSame(request, graph.request())
  assertSame(graph.client(), request.client)
  assertSame(graph.client(), graph.token().client)
  assertSame(graph.token(), graph.token())
  "OK"
}

// The request dispatches calls from the client cache. The suspend token has its own switch.
// @AppGraph$Impl.class:
// 1 NEW AppGraph\$Impl\$SwitchingProvider
// 1 NEW AppGraph\$Impl\$SwitchingSuspendProvider
// 1 INVOKE(STATIC|VIRTUAL) dev/zacsweers/metro/internal/DoubleCheck(\$Companion)?\.switchingProvider
// 0 INVOKE.*SuspendDoubleCheck.*\.switchingProvider
