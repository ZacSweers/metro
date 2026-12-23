@BindingContainer
interface Entries {
  @Multibinds val optionalItems: Map<Int, String>?
}

@DependencyGraph(bindingContainers = [Entries::class])
interface AppGraph {
  val providers: Map<Int, () -> String>

  @Provides @IntoMap @IntKey(1) fun first(): String = "one"
  @Provides @IntoMap @IntKey(2) fun second(): String = "two"
}

fun box(): String {
  val providers = createGraph<AppGraph>().providers
  assertEquals(mapOf(1 to "one", 2 to "two"), providers.mapValues { it.value() })
  return "OK"
}
