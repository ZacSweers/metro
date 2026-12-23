@BindingContainer
class Entries<T : Any>(private val value: T) {
  @Provides @IntoSet fun element(): T = value
}

@DependencyGraph
interface AppGraph {
  @Multibinds val names: Set<String>

  @Provides @IntoSet fun localName(): String = "local"

  @DependencyGraph.Factory
  fun interface Factory {
    fun create(@Includes entries: Entries<String>): AppGraph
  }
}

fun box(): String {
  val graph = createGraphFactory<AppGraph.Factory>().create(Entries("container"))
  assertEquals(setOf("container", "local"), graph.names)
  return "OK"
}
