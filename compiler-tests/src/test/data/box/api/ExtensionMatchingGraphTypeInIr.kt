// WITH_SAMPLE_EXTENSIONS

package test

abstract class TypedScope

interface EntryPoint<T> : Graph<T> {
  val value: T
}

@MergeContributionsInIr
@DependencyGraph(TypedScope::class)
interface Graph<T> {
  @DependencyGraph.Factory
  fun interface Factory {
    fun create(@Provides value: String): Graph<String>
  }
}

fun box(): String {
  val graph = createGraphFactory<Graph.Factory>().create("OK")
  assertEquals("OK", (graph as EntryPoint<*>).value)
  return "OK"
}
