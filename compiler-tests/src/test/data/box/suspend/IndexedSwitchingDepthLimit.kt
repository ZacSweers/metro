// ENABLE_SUSPEND_PROVIDERS
// TEST_SWITCHING_PROVIDER_MODES
// FUNCTION_CHUNKING_FACTOR: 0.04

class Endpoint
@Inject @SingleIn(AppScope::class) class Client(val endpoint: Endpoint)
@Inject @SingleIn(AppScope::class) class Service(val client: Client)
@Inject @SingleIn(AppScope::class) class Repository(val service: Service)
@Inject @SingleIn(AppScope::class) class Store(val repository: Repository)
@Inject @SingleIn(AppScope::class) class Account(val store: Store)
@Inject @SingleIn(AppScope::class) class Profile(val account: Account)
@Inject @SingleIn(AppScope::class) class User(val profile: Profile)
@Inject @SingleIn(AppScope::class) class Session(val user: User)

// The depth limit of two adds a suspend provider getter for Presenter. Its factory needs
// a provider for Screen, whose factory in turn needs a provider for the scoped Session.
@Inject class Screen(val session: Session)
@Inject class Presenter(val screen: Screen)

@DependencyGraph(AppScope::class)
interface AppGraph {
  @Provides @SingleIn(AppScope::class)
  suspend fun provideEndpoint(): Endpoint = Endpoint()

  suspend fun presenter(): Presenter
  suspend fun session(): Session
  suspend fun user(): User
}

fun box(): String = runBlocking {
  val graph = createGraph<AppGraph>()
  val first = graph.presenter()
  val second = graph.presenter()

  assertNotSame(first, second)
  assertNotSame(first.screen, second.screen)
  assertSame(first.screen.session, second.screen.session)
  assertSame(first.screen.session, graph.session())
  assertSame(first.screen.session.user, graph.user())
  "OK"
}
