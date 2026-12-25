// ENABLE_SWITCHING_PROVIDERS: true
// ENABLE_GRAPH_SHARDING: true
// KEYS_PER_GRAPH_SHARD: 3
// STATEMENTS_PER_INIT_FUN: 3
// DONT_SORT_DECLARATIONS

// FILE: Bindings.kt
// EXTERNAL_FILE
@Inject @SingleIn(AppScope::class) class Host
@Inject @SingleIn(AppScope::class) class Client(val host: Host)
@Inject class Request(val client: Client)

@Inject @SingleIn(AppScope::class)
class Session(val request: Provider<Request>, val owner: Lazy<Owner>)

@Inject @SingleIn(AppScope::class) class Owner(val session: Session)

// FILE: Graph.kt
// The first shard needs four initializers including the dispatcher, so initialization splits into chunks.
// The second shard initializes the cycle directly and sets its delegate in the constructor.
@DependencyGraph(AppScope::class)
interface AppGraph {
  val owner: Provider<Owner>
}
