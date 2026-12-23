// WITH_SAMPLE_EXTENSIONS

package test

abstract class GraphParameterScope

interface EntryPoint<T> {
  val value: T
}

@DependencyGraph(GraphParameterScope::class)
interface Graph<T : CharSequence> {
  @DependencyGraph.Factory
  fun interface Factory {
    fun create(@Provides value: String): Graph<String>
  }
}

fun box(): String {
  val graph = createGraphFactory<Graph.Factory>().create("OK")
  val entry: EntryPoint<String> = graph
  return entry.value
}
