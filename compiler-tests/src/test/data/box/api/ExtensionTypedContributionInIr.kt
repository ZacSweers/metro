// WITH_SAMPLE_EXTENSIONS

package test

abstract class TypedScope

interface EntryPoint<T> {
  val value: T
}

@MergeContributionsInIr
@DependencyGraph(TypedScope::class)
interface Graph {
  @Provides fun text(): String = "OK"
}

fun box(): String {
  val graph = createGraph<Graph>()
  val entry = graph as EntryPoint<*>
  assertEquals("OK", entry.value)
  return "OK"
}
