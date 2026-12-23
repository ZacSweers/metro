// MULTIBINDING_CHUNK_SIZE: 2

@DependencyGraph
interface AppGraph {
  // This uses Provider because a map of functions goes through a separate map factory.
  val entries: Map<String, Provider<Set<Int>>>

  @Binds @IntoMap @StringKey("ints") val Set<Int>.ints: Set<Int>

  @Provides @IntoSet fun first(): Int = 1
  @Provides @IntoSet fun second(): Int = 2
  @Provides @ElementsIntoSet fun batch(): List<Int> = listOf(3, 4)
}

fun box(): String {
  val ints = createGraph<AppGraph>().entries.getValue("ints")
  assertEquals(setOf(1, 2, 3, 4), ints())
  return "OK"
}
