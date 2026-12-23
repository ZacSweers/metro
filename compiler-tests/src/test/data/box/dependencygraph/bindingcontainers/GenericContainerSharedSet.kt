@BindingContainer
class Entries<T : Any>(private val value: T) {
  @Provides @IntoSet fun label(): String = value.toString()
}

@DependencyGraph
interface AppGraph {
  val labels: Set<String>

  @DependencyGraph.Factory
  fun interface Factory {
    fun create(@Includes names: Entries<String>, @Includes numbers: Entries<Int>): AppGraph
  }
}

fun box(): String {
  val graph = createGraphFactory<AppGraph.Factory>().create(Entries("one"), Entries(2))
  assertEquals(setOf("one", "2"), graph.labels)
  return "OK"
}
