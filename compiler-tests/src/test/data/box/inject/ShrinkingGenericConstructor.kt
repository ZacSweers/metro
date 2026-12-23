// Both roots use the same class. Each substitution removes one layer.
@Inject class Box<T>(val value: T)

@DependencyGraph
interface AppGraph {
  val single: Box<String>
  val nested: Box<Box<Box<Box<String>>>>

  @Provides fun text(): String = "OK"
}

fun box(): String {
  val graph = createGraph<AppGraph>()
  assertEquals("OK", graph.single.value)
  return graph.nested.value.value.value.value
}
