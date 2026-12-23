@BindingContainer
interface Entries {
  @Multibinds val optionalItems: Map<Int, String>?
}

@DependencyGraph(bindingContainers = [Entries::class])
interface AppGraph {
  @Multibinds val items: Map<Int, String>
  val optionalItems: Map<Int, String>?

  @Provides @IntoMap @IntKey(1) fun first(): String = "one"
}

fun box(): String {
  val graph = createGraph<AppGraph>()
  val expected = mapOf(1 to "one")
  assertEquals(expected, graph.items)
  assertEquals(expected, graph.optionalItems)
  return "OK"
}
