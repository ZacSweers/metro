// MULTIBINDING_CHUNK_SIZE: 2

class Label(val value: String)

@DependencyGraph
interface AppGraph {
  val labels: Map<Int, String>
  val providers: Provider<Map<Int, Provider<String>>>
  val groups: Set<String>
  val child: ChildGraph

  @Provides fun label(): Label = Label("parent")
  @Provides @IntoMap @IntKey(1) fun first(label: Label): String = label.value
  @Provides @IntoMap @IntKey(2) fun second(): String = "two"
  @Provides @IntoMap @IntKey(3) fun third(): String = "three"

  @Provides @ElementsIntoSet fun names(label: Label): List<String> = listOf(label.value)
  @Provides @ElementsIntoSet fun namesA(): List<String> = listOf("two")
  @Provides @ElementsIntoSet fun namesB(): List<String> = listOf("three")
}

@GraphExtension
interface ChildGraph {
  val labels: Map<Int, String>
  val providers: Provider<Map<Int, Provider<String>>>
  val groups: Set<String>

  @Provides fun label(): Label = Label("child")
}

fun box(): String {
  val graph = createGraph<AppGraph>()
  val child = graph.child
  val expected = mapOf(1 to "parent", 2 to "two", 3 to "three")
  val overridden = expected + (1 to "child")
  assertEquals(expected, graph.labels)
  assertEquals(overridden, child.labels)
  assertEquals(expected, graph.providers().mapValues { it.value() })
  assertEquals(overridden, child.providers().mapValues { it.value() })
  assertEquals(expected.values.toSet(), graph.groups)
  assertEquals(overridden.values.toSet(), child.groups)
  return "OK"
}
