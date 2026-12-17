@DependencyGraph
interface AppGraph {
  val map: MutableMap<String, String>
  val set: MutableSet<String>

  @Provides fun provideMap(): MutableMap<String, String> = mutableMapOf()
  @Provides fun provideSet(): MutableSet<String> = mutableSetOf()

  @Provides @IntoMap @StringKey("key") fun mapEntry(): String = "read-only"
  @Provides @IntoSet fun setEntry(): String = "read-only"
}

fun box(): String {
  val graph = createGraph<AppGraph>()
  val map = graph.map
  val set = graph.set
  assertTrue(map.isEmpty())
  assertTrue(set.isEmpty())
  map["key"] = "OK"
  set.add(map.getValue("key"))
  return set.single()
}
