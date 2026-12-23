// WITH_SAMPLE_EXTENSIONS

package test

abstract class MultipleTargetsScope

interface EntryPoint<T> {
  val text: T
}

interface OtherEntryPoint<T> {
  val number: T
}

@DependencyGraph(MultipleTargetsScope::class)
interface Graph {
  @Provides fun text(): String = "OK"
  @Provides fun number(): Int = 42
}

fun box(): String {
  val graph = createGraph<Graph>()
  assertEquals(42, graph.number)
  return graph.text
}
