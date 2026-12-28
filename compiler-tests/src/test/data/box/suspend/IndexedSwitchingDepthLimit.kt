// ENABLE_SUSPEND_PROVIDERS
// TEST_SWITCHING_PROVIDER_MODES
// INDEXED_BINDING_CACHE_THRESHOLD: 2
// FUNCTION_CHUNKING_FACTOR: 0.04

class Endpoint
@Inject @SingleIn(AppScope::class) class User(val endpoint: Endpoint)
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
