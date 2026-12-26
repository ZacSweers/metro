// TEST_SWITCHING_PROVIDER_MODES

@Inject @SingleIn(AppScope::class) class Account
@Inject @SingleIn(AppScope::class) class Theme

@Inject @SingleIn(AppScope::class) class Endpoint
@Inject @SingleIn(AppScope::class) class Client(val endpoint: Endpoint)
@Inject @SingleIn(AppScope::class) class Service(val client: Client)
@Inject @SingleIn(AppScope::class) class Repository(val service: Service)
@Inject @SingleIn(AppScope::class) class Store(val repository: Repository)
@Inject @SingleIn(AppScope::class) class Session(val store: Store, val account: Account)
@Inject @SingleIn(AppScope::class) class Model(val session: Session)
@Inject @SingleIn(AppScope::class) class State(val model: Model, val theme: Theme)

@AssistedInject class Screen(@Assisted val id: Int, val account: Account)

@AssistedFactory
fun interface ScreenFactory {
  fun create(id: Int): Screen
}

class View {
  @Inject lateinit var theme: Theme
}

class Presenter {
  @Inject lateinit var state: State
}

// The factory and members injector need providers for Account and Theme. Direct injection
// reads State from the same indexed cache as the accessor.
@DependencyGraph(AppScope::class)
interface AppGraph {
  val factory: ScreenFactory
  val injector: MembersInjector<View>
  val state: State
  fun inject(presenter: Presenter)
}

fun box(): String {
  val graph = createGraph<AppGraph>()
  val screen = graph.factory.create(42)
  val view = View()
  graph.injector.injectMembers(view)
  val presenter = Presenter()
  graph.inject(presenter)

  assertEquals(42, screen.id)
  assertSame(graph.state, presenter.state)
  assertSame(screen.account, presenter.state.model.session.account)
  assertSame(view.theme, presenter.state.theme)
  return "OK"
}
