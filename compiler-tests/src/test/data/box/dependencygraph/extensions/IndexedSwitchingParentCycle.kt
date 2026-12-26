// TEST_SWITCHING_PROVIDER_MODES

@Inject @SingleIn(AppScope::class) class Host
@Inject @SingleIn(AppScope::class) class Endpoint(val host: Host)
@Inject @SingleIn(AppScope::class) class Client(val endpoint: Endpoint)
@Inject @SingleIn(AppScope::class) class Service(val client: Client)
@Inject @SingleIn(AppScope::class) class Repository(val service: Service)
@Inject @SingleIn(AppScope::class) class Store(val repository: Repository)
@Inject @SingleIn(AppScope::class) class Session(val store: Store)
@Inject @SingleIn(AppScope::class) class Account(val session: Session)

@Inject @SingleIn(AppScope::class)
class Router(val account: Account, val screen: Provider<Screen>)
@Inject @SingleIn(AppScope::class)
class Screen(val router: Router)

@DependencyGraph(AppScope::class)
interface AppGraph {
  val account: Account
  val screen: Screen
  val child: ChildGraph
}

@GraphExtension
interface ChildGraph {
  val router: Provider<Router>
}

fun box(): String {
  val graph = createGraph<AppGraph>()
  val child = graph.child
  val router = child.router()
  assertSame(child.router, child.router)
  assertSame(graph.account, router.account)
  assertSame(graph.screen, router.screen())
  assertSame(router, graph.screen.router)
  return "OK"
}
