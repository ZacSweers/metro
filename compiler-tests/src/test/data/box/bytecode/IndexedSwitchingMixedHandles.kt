// ENABLE_SWITCHING_PROVIDERS: true
// INDEXED_BINDING_CACHE: VALUE_ONLY
// CHECK_BYTECODE_TEXT
// FILE: Graph.kt

interface Store
@Inject @SingleIn(AppScope::class) class RealStore : Store
@Inject @SingleIn(AppScope::class) class Config
@Inject @SingleIn(AppScope::class) class Client(val config: Config)
@Inject @SingleIn(AppScope::class) class Service(val client: Client, val store: RealStore)
@Inject @SingleIn(AppScope::class) class Session(val service: Service)
@Inject @SingleIn(AppScope::class) class Profile(val session: Session)
@Inject @SingleIn(AppScope::class) class Settings(val session: Session)
@Inject @SingleIn(AppScope::class) class Model(val profile: Profile, val settings: Settings)
@Inject @SingleIn(AppScope::class) class Presenter(val model: Model)
@Inject @SingleIn(AppScope::class) class Screen(val presenter: Presenter)

@DependencyGraph(AppScope::class)
interface AppGraph {
  val store: Provider<Store>
  val config: Lazy<Config>
  val screen: Screen

  @Binds val RealStore.bind: Store
}

// FILE: Test.kt

fun box(): String {
  val graph = createGraph<AppGraph>()
  val store = graph.store
  val config = graph.config
  assertFalse(config.isInitialized())

  val screen = graph.screen
  assertSame(screen, graph.screen)
  val model = screen.presenter.model
  val session = model.profile.session
  assertSame(session, model.settings.session)
  assertSame(store, graph.store)
  assertSame(store(), session.service.store)
  assertTrue(config.isInitialized())
  assertSame(config.value, session.service.client.config)
  return "OK"
}

// Store's alias and Config's lazy accessor need handles. The eight other values share a cache.
// @AppGraph$Impl.class:
// 1 NEW dev/zacsweers/metro/internal/IndexedBindingCache
// 2 INVOKE(STATIC|VIRTUAL) dev/zacsweers/metro/internal/DoubleCheck(\$Companion)?\.switchingProvider
