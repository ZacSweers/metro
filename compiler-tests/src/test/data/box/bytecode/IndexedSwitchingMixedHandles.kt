// ENABLE_SWITCHING_PROVIDERS: true
// INDEXED_BINDING_CACHE: VALUE_ONLY
// INDEXED_BINDING_CACHE_THRESHOLD: 2
// CHECK_BYTECODE_TEXT
// FILE: Graph.kt

interface Store
@Inject @SingleIn(AppScope::class) class RealStore : Store
@Inject @SingleIn(AppScope::class) class Config
@Inject @SingleIn(AppScope::class) class Service(val config: Config, val store: RealStore)
@Inject @SingleIn(AppScope::class) class Session(val service: Service)
@Inject @SingleIn(AppScope::class) class Profile(val session: Session)
@Inject @SingleIn(AppScope::class) class Settings(val session: Session)
@Inject @SingleIn(AppScope::class) class Model(val profile: Profile, val settings: Settings)

@DependencyGraph(AppScope::class)
interface AppGraph {
  val store: Provider<Store>
  val config: Lazy<Config>
  val model: Model

  @Binds val RealStore.bind: Store
}

// FILE: Test.kt

fun box(): String {
  val graph = createGraph<AppGraph>()
  val store = graph.store
  val config = graph.config
  assertFalse(config.isInitialized())

  val model = graph.model
  assertSame(model, graph.model)
  val session = model.profile.session
  assertSame(session, model.settings.session)
  assertSame(store, graph.store)
  assertSame(store(), session.service.store)
  assertTrue(config.isInitialized())
  assertSame(config.value, session.service.config)
  return "OK"
}

// Store's alias and Config's lazy accessor need handles. The other values share a cache.
// @AppGraph$Impl.class:
// 1 NEW dev/zacsweers/metro/internal/IndexedBindingCache
// 2 final Ldev/zacsweers/metro/Provider;
// 2 INVOKE(STATIC|VIRTUAL) dev/zacsweers/metro/internal/DoubleCheck(\$Companion)?\.switchingProvider
