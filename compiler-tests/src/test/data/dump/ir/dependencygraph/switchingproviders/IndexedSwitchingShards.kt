// ENABLE_SWITCHING_PROVIDERS: true
// INDEXED_BINDING_CACHE: VALUE_ONLY
// ENABLE_GRAPH_SHARDING: true
// INDEXED_BINDING_CACHE_THRESHOLD: 4
// KEYS_PER_GRAPH_SHARD: 4
// STATEMENTS_PER_INIT_FUN: 3
// DONT_SORT_DECLARATIONS

// FILE: Bindings.kt
// EXTERNAL_FILE
@Inject @SingleIn(AppScope::class) class Host
@Inject @SingleIn(AppScope::class) class Client(val host: Host)
@Inject @SingleIn(AppScope::class) class Repository(val client: Client)
@Inject @SingleIn(AppScope::class) class Service(val repository: Repository)
@Inject @SingleIn(AppScope::class) class Session(val service: Service)
@Inject class Request(val session: Session)

// FILE: Graph.kt
// The second shard reads the first shard's cached service. The session needs a provider
// because callers can request it as a Lazy.
@DependencyGraph(AppScope::class)
interface AppGraph {
  val request: Provider<Request>
  val session: Lazy<Session>
  val service: Service
}
