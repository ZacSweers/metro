class Store

@DependencyGraph(AppScope::class)
interface Root {
  val stores: Provider<Map<String, Provider<Store>>>
  val screen: Screen

  @Provides @SingleIn(AppScope::class)
  fun catalog(): Map<String, Provider<Store>> = mapOf("feed" to providerOf(Store()))
}

@GraphExtension
interface Screen {
  val stores: Lazy<Map<String, Provider<Store>>>
}

fun box(): String {
  // Both views must read the parent's scoped map and the provider it contains.
  val root = createGraph<Root>()
  val child = root.screen.stores
  assertFalse(child.isInitialized())
  val stores = root.stores()
  assertSame(stores, child.value)
  assertSame(stores.getValue("feed"), child.value.getValue("feed"))
  return "OK"
}
