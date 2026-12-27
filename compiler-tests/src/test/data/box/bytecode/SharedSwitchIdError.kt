// ENABLE_SWITCHING_PROVIDERS: true
// ENABLE_SUSPEND_PROVIDERS
// WITH_COROUTINES
// STATEMENTS_PER_INIT_FUN: 2
// CHECK_BYTECODE_TEXT
// FILE: Graph.kt

@Inject @SingleIn(AppScope::class) class Host
@Inject @SingleIn(AppScope::class) class Client(val host: Host)
@Inject class Request(val client: Client)

class Token(val client: Client)
@Inject @SingleIn(AppScope::class) class Connection(val token: Token)
@Inject class Session(val connection: Connection)

/** Each provider kind has two scoped IDs and one stored ID. */
@DependencyGraph(AppScope::class)
interface Graph {
  val host: Provider<Host>
  val client: Provider<Client>
  val request: Provider<Request>
  val token: SuspendProvider<Token>
  val connection: SuspendProvider<Connection>
  val session: SuspendProvider<Session>

  @Provides @SingleIn(AppScope::class)
  suspend fun provideToken(client: Client): Token = Token(client)
}

@DependencyGraph(AppScope::class)
interface SmallGraph {
  val host: Provider<Host>
  val client: Provider<Client>
}

// FILE: Test.kt

import dev.zacsweers.metro.internal.SuspendSwitchingProvider
import dev.zacsweers.metro.internal.SwitchingProvider

fun box(): String = runBlocking {
  val graph = createGraph<Graph>()
  val sync = graph.request as SwitchingProvider
  val deferred = graph.session as SuspendSwitchingProvider

  // The first and last chunks reject -1 and 3. The router rejects 4.
  for (id in listOf(-1, 3, 4)) {
    val error = runCatching { sync(id) }.exceptionOrNull()
    check(error is IllegalStateException && error.message == "Unexpected SwitchingProvider id: $id")
    val failure = runCatching { deferred(id) }.exceptionOrNull()
    check(failure is IllegalStateException && failure.message == "Unexpected SwitchingSuspendProvider id: $id")
  }

  assertSame(graph.request().client, graph.session().connection.token.client)
  val small = createGraph<SmallGraph>()
  assertSame(small.client().host, small.host())
  "OK"
}

// @Graph$Impl$SwitchingProvider.class:
// 3 INVOKESTATIC .*\.unexpectedId
// 1 Unexpected SwitchingProvider id
// @Graph$Impl$SwitchingSuspendProvider.class:
// 3 INVOKESTATIC .*\.unexpectedId
// 1 Unexpected SwitchingSuspendProvider id
// @SmallGraph$Impl$SwitchingProvider.class:
// 0 unexpectedId
// 1 Unexpected SwitchingProvider id
