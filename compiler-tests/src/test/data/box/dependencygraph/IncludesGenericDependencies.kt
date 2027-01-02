interface Dependencies<T> {
  val value: T
}

@DependencyGraph
interface Graph {
  val text: String
  val number: Int

  @DependencyGraph.Factory
  fun interface Factory {
    fun create(@Includes text: Dependencies<String>, @Includes number: Dependencies<Int>): Graph
  }
}

class Input<T>(override val value: T) : Dependencies<T>

fun box(): String {
  val graph = createGraphFactory<Graph.Factory>().create(Input("OK"), Input(42))
  assertEquals(42, graph.number)
  return graph.text
}
