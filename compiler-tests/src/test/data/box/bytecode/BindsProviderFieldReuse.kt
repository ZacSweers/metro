// CHECK_BYTECODE_TEXT
// FILE: Graph.kt

var storesCreated = 0

interface Store
interface LocalStore : Store

@Inject @SingleIn(AppScope::class)
class RealStore : LocalStore {
  init {
    storesCreated++
  }
}

@Inject @SingleIn(AppScope::class) class User

@DependencyGraph(AppScope::class)
interface AppGraph {
  // A second alias makes the stored provider type differ from the accessor's return type.
  @Binds val RealStore.local: LocalStore
  @Binds val LocalStore.bind: Store

  val store: Provider<Store>
  val localStore: Provider<LocalStore>
  val storeFactory: () -> Store
  val realStore: RealStore
  val user: User
}

// FILE: Test.kt

fun box(): String {
  storesCreated = 0
  val graph = createGraph<AppGraph>()
  assertSame(graph.store, graph.store)
  assertSame<Provider<*>>(graph.store, graph.localStore)

  // JS needs a function adapter and should cache it.
  assertSame(graph.storeFactory, graph.storeFactory)
  assertEquals(0, storesCreated)

  assertSame(graph.store(), graph.realStore)
  assertSame(graph.storeFactory(), graph.realStore)
  assertEquals(1, storesCreated)
  return "OK"
}

// Only RealStore and User need provider fields.
// @AppGraph$Impl.class:
// 2 PUTFIELD .* : Ldev/zacsweers/metro/(Provider|internal/DoubleCheck);
