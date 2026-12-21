@DependencyGraph
interface AppGraph {
  val entries: Map<String, Int>

  @Provides
  @IntoMap
  @get:StringKey("getter")
  val first: Int get() = 1

  @Provides
  @get:IntoMap
  @StringKey("property")
  val second: Int get() = 2
}

fun box(): String {
  assertEquals(mapOf("getter" to 1, "property" to 2), createGraph<AppGraph>().entries)
  return "OK"
}
