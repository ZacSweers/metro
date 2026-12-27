// ENABLE_SWITCHING_PROVIDERS: true
// ENABLE_SUSPEND_PROVIDERS
// WITH_COROUTINES
// STATEMENTS_PER_INIT_FUN: 2
// CHECK_BYTECODE_TEXT
// FILE: Graph.kt

@Inject class Request
@Inject @SingleIn(AppScope::class) class Client(val request: Request)

class Token(val session: SuspendProvider<Session>)
@Inject @SingleIn(AppScope::class) class Session(val token: Token)

@DependencyGraph(AppScope::class)
interface AppGraph {
  val client: Provider<Client>
  val request: Provider<Request>
  val session: SuspendProvider<Session>
  val token: SuspendProvider<Token>

  @Provides suspend fun token(session: SuspendProvider<Session>): Token = Token(session)
}

// FILE: Test.kt

fun box(): String = runBlocking {
  val graph = createGraph<AppGraph>()
  val other = createGraph<AppGraph>()
  val client = graph.client
  val request = graph.request
  val session = graph.session
  val token = graph.token

  // Each cache can call the unscoped provider that dispatches its own initialization.
  assertSame(client(), client())
  assertNotSame(client().request, request())
  assertNotSame(request(), request())
  assertNotSame(client(), other.client())

  // The suspend cycle closes after the last init chunk.
  assertSame(session(), session().token.session())
  assertSame(session(), token().session())
  assertNotSame(session().token, token())
  assertNotSame(token(), token())
  assertNotSame(session(), other.session())
  "OK"
}

// Each switch has one scoped and one unscoped binding.
// @AppGraph$Impl.class:
// 1 NEW AppGraph\$Impl\$SwitchingProvider
// 1 NEW AppGraph\$Impl\$SwitchingSuspendProvider
// 1 INVOKE(STATIC|VIRTUAL) dev/zacsweers/metro/internal/DoubleCheck(\$Companion)?\.switchingProvider
// 1 INVOKEVIRTUAL dev/zacsweers/metro/internal/SuspendDoubleCheck\$Companion\.switchingProvider
