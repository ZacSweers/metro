// TEST_SWITCHING_PROVIDER_MODES

interface Plugin
class Secondary : Plugin

@Inject @SingleIn(AppScope::class) class Endpoint
@Inject @SingleIn(AppScope::class) class Client(val endpoint: Endpoint)
@Inject @SingleIn(AppScope::class) class Service(val client: Client)
@Inject @SingleIn(AppScope::class) class Repository(val service: Service)
@Inject @SingleIn(AppScope::class) class Store(val repository: Repository)
@Inject @SingleIn(AppScope::class) class Session(val store: Store)
@Inject @SingleIn(AppScope::class) class Account(val session: Session)
@Inject @SingleIn(AppScope::class) class Primary(val account: Account) : Plugin
@Inject @SingleIn(AppScope::class) class Registry(val primary: Primary)

@DependencyGraph(AppScope::class)
interface AppGraph {
  val plugins: Set<Plugin>
  val registry: Registry
  val child: ChildGraph

  @Binds @IntoSet val Primary.bind: Plugin

  @Provides @SingleIn(AppScope::class) @IntoSet fun secondary(): Plugin = Secondary()
}

@GraphExtension
interface ChildGraph {
  val registry: Registry
}

fun box(): String {
  val graph = createGraph<AppGraph>()

  // The child reads the parent's Registry. Its Primary comes from the same slot as the alias.
  val registry = graph.child.registry
  val plugins = graph.plugins
  val secondary = plugins.filterIsInstance<Secondary>().single()

  assertSame(graph.registry, registry)
  assertSame(registry.primary, plugins.filterIsInstance<Primary>().single())
  assertSame(secondary, graph.plugins.filterIsInstance<Secondary>().single())
  return "OK"
}
