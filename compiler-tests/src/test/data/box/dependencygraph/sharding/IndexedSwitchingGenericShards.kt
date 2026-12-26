// TEST_SWITCHING_PROVIDER_MODES
// ENABLE_GRAPH_SHARDING: true
// KEYS_PER_GRAPH_SHARD: 8

private var missingCalls = 0

// Service and its seven dependencies fill the first shard.
class Host<T>(val graph: AppGraph<T>)
@Inject @SingleIn(AppScope::class) class Client<T>(val host: Host<T>, val missing: String?)
@Inject @SingleIn(AppScope::class) class Repository<T>(val client: Client<T>)
@Inject @SingleIn(AppScope::class) class Config<T>(val host: Host<T>)
@Inject @SingleIn(AppScope::class) class Database<T>(val config: Config<T>)
@Inject @SingleIn(AppScope::class) class Store<T>(val database: Database<T>)
@Inject @SingleIn(AppScope::class) class Service<T>(val repository: Repository<T>, val store: Store<T>)

@Inject @SingleIn(AppScope::class) class Session<T>(val service: Service<T>)
@Inject @SingleIn(AppScope::class) class Profile<T>(val session: Session<T>)
@Inject @SingleIn(AppScope::class) class Settings<T>(val session: Session<T>)
@Inject @SingleIn(AppScope::class) class Model<T>(val profile: Profile<T>, val settings: Settings<T>)
@Inject @SingleIn(AppScope::class) class Presenter<T>(val model: Model<T>)
@Inject @SingleIn(AppScope::class) class Screen<T>(val presenter: Presenter<T>)
@Inject @SingleIn(AppScope::class) class Router<T>(val screen: Screen<T>)
@Inject @SingleIn(AppScope::class) class Panel<T>(val router: Router<T>, val missing: String?)

@DependencyGraph(AppScope::class)
interface AppGraph<T> {
  val panel: Panel<T>
  val service: Service<T>
  val missing: String?

  @Provides @SingleIn(AppScope::class)
  fun provideHost(): Host<T> = Host(this)

  @Provides @SingleIn(AppScope::class)
  fun provideMissing(): String? {
    missingCalls++
    return null
  }
}

fun box(): String {
  missingCalls = 0
  val graph = createGraph<AppGraph<String>>()
  assertEquals(0, missingCalls)

  val panel = graph.panel
  assertSame(panel, graph.panel)
  val model = panel.router.screen.presenter.model
  assertSame(graph.service, model.profile.session.service)
  assertSame(model.profile.session, model.settings.session)
  assertSame(graph, graph.service.repository.client.host.graph)
  assertNull(graph.service.repository.client.missing)
  assertNull(panel.missing)
  assertNull(graph.missing)
  assertEquals(1, missingCalls)

  val other = createGraph<AppGraph<Int>>()
  assertNull(other.panel.missing)
  assertSame(other, other.service.repository.client.host.graph)
  assertEquals(2, missingCalls)
  return "OK"
}
