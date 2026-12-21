// METRO_JVM_ONLY
// OMIT_REDUNDANT_MIRRORS: false

@DependencyGraph
abstract class Graph {
  @Provides @IntoSet val b: String = "regular"
  @Provides @IntoSet @JvmField val a: String = "field"

  abstract val entries: Set<String>
}

fun box(): String {
  assertEquals(listOf("field", "regular"), createGraph<Graph>().entries.toList())
  return "OK"
}
