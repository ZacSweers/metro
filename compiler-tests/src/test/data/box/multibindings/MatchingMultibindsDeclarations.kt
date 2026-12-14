@BindingContainer
interface Defaults {
  @Multibinds fun names(): Set<String>
  @Multibinds(allowEmpty = true) fun counts(): Map<String, Int>
}

@DependencyGraph(bindingContainers = [Defaults::class])
interface AppGraph {
  @Multibinds(allowEmpty = false) val names: Set<String>
  @Multibinds(allowEmpty = true) val counts: Map<String, Int>

  @Provides @IntoSet fun name(): String = "OK"
}

fun box(): String {
  val graph = createGraph<AppGraph>()
  assertTrue(graph.counts.isEmpty())
  return graph.names.single()
}
