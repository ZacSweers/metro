@DependencyGraph
interface AppGraph {
  @Multibinds(allowEmpty = true) fun names(): Set<String>
  val groups: Set<Set<String>>

  @Provides @IntoSet fun group(): Set<String> = setOf("name")
}

fun box(): String {
  val graph = createGraph<AppGraph>()
  assertTrue(graph.names().isEmpty())
  assertEquals(setOf(setOf("name")), graph.groups)
  return "OK"
}
