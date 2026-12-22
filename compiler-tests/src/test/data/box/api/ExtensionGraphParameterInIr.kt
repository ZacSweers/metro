// WITH_SAMPLE_EXTENSIONS

package test

abstract class NestedParameterScope

interface EntryPoint<T> {
  val value: T
}

@MergeContributionsInIr
@DependencyGraph(NestedParameterScope::class)
interface Graph<T : Any> {
  @DependencyGraph.Factory
  fun interface Factory {
    fun create(@Provides values: List<String?>): Graph<String>
  }
}

fun box(): String {
  val expected = listOf(null, "OK")
  val graph = createGraphFactory<Graph.Factory>().create(expected)
  assertEquals(expected, (graph as EntryPoint<*>).value)
  return "OK"
}
