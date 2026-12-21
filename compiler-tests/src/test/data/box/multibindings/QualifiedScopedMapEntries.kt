@Target(AnnotationTarget.CLASS, AnnotationTarget.FUNCTION)
@Scope
annotation class PerGraph

@Target(AnnotationTarget.PROPERTY, AnnotationTarget.FUNCTION)
@Qualifier
annotation class Group(val name: String)

@Target(AnnotationTarget.FUNCTION)
@MapKey
annotation class EntryKey(val value: String)

class Item

@PerGraph
@DependencyGraph
interface AppGraph {
  @Group("first") val first: Map<String, Item>
  @Group("second") val second: Map<String, Item>

  @Provides @IntoMap @Group("first") @EntryKey("a") @PerGraph fun a(): Item = Item()
  @Provides @IntoMap @Group("second") @EntryKey("b") @PerGraph fun b(): Item = Item()
}

fun box(): String {
  val graph = createGraph<AppGraph>()
  assertEquals(setOf("a"), graph.first.keys)
  assertEquals(setOf("b"), graph.second.keys)
  assertSame(graph.first.getValue("a"), graph.first.getValue("a"))
  assertSame(graph.second.getValue("b"), graph.second.getValue("b"))
  return "OK"
}
