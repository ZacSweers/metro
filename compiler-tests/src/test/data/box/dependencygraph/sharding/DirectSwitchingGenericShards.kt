// ENABLE_SWITCHING_PROVIDERS: true
// ENABLE_GRAPH_SHARDING: true
// KEYS_PER_GRAPH_SHARD: 3
// STATEMENTS_PER_INIT_FUN: 3

class Host<T>(val graph: AppGraph<T>)
@Inject @SingleIn(AppScope::class) class Client<T>(val host: Host<T>)
@Inject class Request<T>(val client: Client<T>)

// The cycle lives in the second shard and reads the request provider from the first.
@Inject @SingleIn(AppScope::class)
class Session<T>(val request: Provider<Request<T>>, val owner: Lazy<Owner<T>>)

@Inject @SingleIn(AppScope::class) class Owner<T>(val session: Session<T>)

@DependencyGraph(AppScope::class)
interface AppGraph<T> {
  val owner: Provider<Owner<T>>
  val session: Provider<Session<T>>
  val host: Provider<Host<T>>
  val client: Provider<Client<T>>

  @Provides @SingleIn(AppScope::class)
  fun provideHost(): Host<T> = Host(this)
}

fun box(): String {
  val graph = createGraph<AppGraph<String>>()
  val session = graph.session()
  val owner = session.owner.value
  assertSame(owner, graph.owner())
  assertSame(session, owner.session)

  val first = session.request()
  val second = session.request()
  assertNotSame(first, second)
  assertSame(first.client, second.client)
  assertSame(first.client, graph.client())
  assertSame(first.client.host, graph.host())
  assertSame(graph, first.client.host.graph)
  return "OK"
}
