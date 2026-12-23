@BindingContainer
class Entries<T : Any>(private val value: T) {
  @Provides @IntoSet fun element(): T = value
  @Provides @IntoMap @StringKey("entry") fun entry(): T = value
}

@DependencyGraph
interface AppGraph {
  val names: Set<String>
  val numbers: Set<Int>
  val namesByKey: Map<String, String>
  val numbersByKey: Map<String, Int>

  @DependencyGraph.Factory
  fun interface Factory {
    fun create(@Includes names: Entries<String>, @Includes numbers: Entries<Int>): AppGraph
  }
}

fun box(): String {
  val graph = createGraphFactory<AppGraph.Factory>().create(Entries("one"), Entries(2))
  assertEquals(setOf("one"), graph.names)
  assertEquals(setOf(2), graph.numbers)
  assertEquals(mapOf("entry" to "one"), graph.namesByKey)
  assertEquals(mapOf("entry" to 2), graph.numbersByKey)
  return "OK"
}
