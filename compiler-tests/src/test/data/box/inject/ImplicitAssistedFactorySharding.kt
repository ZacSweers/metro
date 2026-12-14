// ENABLE_GRAPH_SHARDING: true
// KEYS_PER_GRAPH_SHARD: 2
// The generated body reads its target's dependencies across shards.
@Inject @SingleIn(AppScope::class) class ApiService

@Inject @SingleIn(AppScope::class) class Database(val api: ApiService)

@Inject @SingleIn(AppScope::class) class Repository(val database: Database)

@Inject class Logger(val repository: Repository)

@AssistedInject
class LoginScreen(
  val api: ApiService,
  val repository: Repository,
  val logger: Logger,
  @Assisted val token: String,
)

@AssistedInject
class Clock(val database: Database)

@DependencyGraph(AppScope::class)
interface AppGraph {
  val repository: Repository

  fun createLoginScreen(token: String): LoginScreen

  val clock: Clock
}

// Two @AssistedFactory types share a target field. The implicit member reads it too.
abstract class SharedFieldScope private constructor()

@Inject @SingleIn(SharedFieldScope::class) class SharedApiService

@Inject @SingleIn(SharedFieldScope::class) class SharedDatabase(val api: SharedApiService)

@AssistedInject
class SharedLoginScreen(
  val api: SharedApiService,
  val database: SharedDatabase,
  @Assisted val token: String,
)

@AssistedFactory
fun interface LoginScreenFactory1 {
  fun create(token: String): SharedLoginScreen
}

@AssistedFactory
fun interface LoginScreenFactory2 {
  fun create(token: String): SharedLoginScreen
}

@DependencyGraph(SharedFieldScope::class)
interface SharedFieldGraph {
  val factory1: LoginScreenFactory1
  val factory2: LoginScreenFactory2
  val database: SharedDatabase

  fun createLoginScreen(token: String): SharedLoginScreen
}

fun box(): String {
  // Dependencies across shards
  val graph = createGraph<AppGraph>()
  val screen = graph.createLoginScreen("token")
  assertEquals("token", screen.token)
  assertSame(graph.repository, screen.repository)
  assertSame(graph.repository.database.api, screen.api)
  assertSame(graph.repository.database, graph.clock.database)

  // Shared target field
  val sharedGraph = createGraph<SharedFieldGraph>()
  val fromFactory1 = sharedGraph.factory1.create("a")
  val fromFactory2 = sharedGraph.factory2.create("b")
  val fromMember = sharedGraph.createLoginScreen("c")
  assertEquals("c", fromMember.token)
  assertSame(sharedGraph.database, fromMember.database)
  assertSame(fromFactory1.api, fromMember.api)
  assertSame(fromFactory2.database, fromMember.database)
  return "OK"
}
