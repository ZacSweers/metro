@BindingContainer
class Entries<T : Any>(private val value: T) {
  @Provides @IntoSet fun element(): T = value
}

@DependencyGraph
interface AppGraph {
  val names: Set<String>
  @Multibinds(allowEmpty = true) val optionalNames: Set<String>?

  @DependencyGraph.Factory
  fun interface Factory {
    fun create(@Includes entries: Entries<String>): AppGraph
  }
}

fun box(): String {
  val graph = createGraphFactory<AppGraph.Factory>().create(Entries("one"))
  assertEquals(setOf("one"), graph.names)
  assertEquals(setOf("one"), graph.optionalNames)
  return "OK"
}
