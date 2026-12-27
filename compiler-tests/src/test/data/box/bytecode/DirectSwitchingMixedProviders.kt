// ENABLE_SWITCHING_PROVIDERS: true
// ENABLE_SUSPEND_PROVIDERS
// WITH_COROUTINES
// CHECK_BYTECODE_TEXT
// FILE: Graph.kt

@Inject @SingleIn(AppScope::class) class Host
@Inject @SingleIn(AppScope::class) class Client(val host: Host)
@Inject class Request(val client: Client)

class Token(val client: Client)
@Inject @SingleIn(AppScope::class) class Connection(val token: Token)
@Inject class Session(val connection: Connection)

@DependencyGraph(AppScope::class)
interface AppGraph {
  val host: Provider<Host>
  val client: Provider<Client>
  val request: Provider<Request>
  val token: SuspendProvider<Token>
  val connection: SuspendProvider<Connection>
  val session: SuspendProvider<Session>

  @Provides @SingleIn(AppScope::class)
  suspend fun provideToken(client: Client): Token = Token(client)
}

// FILE: Test.kt

fun box(): String = runBlocking {
  val graph = createGraph<AppGraph>()
  val session = graph.session()
  val request = graph.request()

  assertNotSame(session, graph.session())
  assertNotSame(request, graph.request())
  assertSame(session.connection, graph.connection())
  assertSame(session.connection.token, graph.token())
  assertSame(session.connection.token.client, request.client)
  assertSame(request.client, graph.client())
  assertSame(request.client.host, graph.host())
  "OK"
}

// Each unscoped provider also dispatches both scoped bindings of its kind.
// @AppGraph$Impl.class:
// 1 NEW AppGraph\$Impl\$SwitchingProvider
// 1 NEW AppGraph\$Impl\$SwitchingSuspendProvider
// 2 INVOKE(STATIC|VIRTUAL) dev/zacsweers/metro/internal/DoubleCheck(\$Companion)?\.switchingProvider
// 2 INVOKEVIRTUAL dev/zacsweers/metro/internal/SuspendDoubleCheck\$Companion\.switchingProvider
// 0 PUTFIELD .* Ldev/zacsweers/metro/internal/(Suspend)?SwitchingProvider;
