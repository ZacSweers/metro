// A companion that already names the graph factory as its supertype still gets the generated
// creator function.
@DependencyGraph
interface AppGraph {
  val value: String

  @DependencyGraph.Factory
  fun interface Factory {
    fun create(@Provides value: String): AppGraph
  }

  companion object : Factory
}

fun box(): String {
  val factory: AppGraph.Factory = AppGraph
  assertEquals("factory", factory.create("factory").value)
  assertEquals("direct", AppGraph.create("direct").value)
  return "OK"
}
