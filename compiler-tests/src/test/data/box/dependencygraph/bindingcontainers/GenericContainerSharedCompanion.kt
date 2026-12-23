@BindingContainer
class Entries<T : Any>(private val value: T) {
  @Provides fun value(): T = value

  companion object {
    var calls = 0

    @Provides fun enabled(): Boolean = true

    @Provides @IntoSet fun label(): String {
      calls++
      return "shared"
    }
  }
}

@DependencyGraph
interface AppGraph {
  val labels: Set<String>
  val enabled: Boolean
  val name: String
  val number: Int

  @DependencyGraph.Factory
  fun interface Factory {
    fun create(@Includes names: Entries<String>, @Includes numbers: Entries<Int>): AppGraph
  }
}

fun box(): String {
  val graph = createGraphFactory<AppGraph.Factory>().create(Entries("one"), Entries(2))
  assertEquals(setOf("shared"), graph.labels)
  assertEquals(1, Entries.calls)
  assertTrue(graph.enabled)
  assertEquals("one", graph.name)
  assertEquals(2, graph.number)
  return "OK"
}
