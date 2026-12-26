// ENABLE_SWITCHING_PROVIDERS: true
// INDEXED_BINDING_CACHE: VALUE_ONLY
// CHECK_BYTECODE_TEXT
// FILE: Graph.kt

@Inject @SingleIn(AppScope::class) class Config
@Inject class Client(val config: Config)
@Inject class View

@Inject class Screen(val client: Client) {
  lateinit var view: View

  @Inject fun attach(view: View) {
    this.view = view
  }
}

@Inject @SingleIn(AppScope::class) class Endpoint
@Inject @SingleIn(AppScope::class) class Service(val endpoint: Endpoint)
@Inject @SingleIn(AppScope::class) class Repository(val service: Service)
@Inject @SingleIn(AppScope::class) class Store(val repository: Repository)
@Inject @SingleIn(AppScope::class) class Session(val store: Store)
@Inject @SingleIn(AppScope::class) class Account(val session: Session)
@Inject @SingleIn(AppScope::class) class Profile(val account: Account)
@Inject @SingleIn(AppScope::class) class User(val profile: Profile)

@DependencyGraph(AppScope::class)
interface AppGraph {
  val screen: Screen
  val client: Client
  val user: User
}

// FILE: Test.kt

fun box(): String {
  val graph = createGraph<AppGraph>()
  val screen = graph.screen
  assertNotSame(screen.view, graph.screen.view)
  val client = graph.client
  assertNotSame(screen.client, client)
  assertSame(screen.client.config, client.config)
  return "OK"
}

// Screen uses Client.MetroFactory because the getter only supplies a Client.
// @AppGraph$Impl.class:
// 1 NEW dev/zacsweers/metro/internal/IndexedBindingCache
// 1 INVOKE.*\.switchingProvider
