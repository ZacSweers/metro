// WITH_SAMPLE_EXTENSIONS

package test

abstract class MultipleTargetsScope

interface EntryPoint<T> {
  val text: T
}

interface OtherEntryPoint<T> {
  val number: T
}

@DependencyGraph(MultipleTargetsScope::class, excludes = [OtherEntryPoint::class])
interface Graph {
  @Provides fun text(): String = "OK"
}

@MergeContributionsInIr
@DependencyGraph(MultipleTargetsScope::class, excludes = [OtherEntryPoint::class])
interface IrGraph {
  @Provides fun text(): String = "OK"
}

fun box(): String {
  val graph = createGraph<Graph>()
  val irGraph = createGraph<IrGraph>()
  assertFalse(graph is OtherEntryPoint<*>)
  assertFalse(irGraph is OtherEntryPoint<*>)
  assertEquals("OK", (irGraph as EntryPoint<*>).text)
  return graph.text
}
