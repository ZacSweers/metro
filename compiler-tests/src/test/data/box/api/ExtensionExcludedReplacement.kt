// WITH_SAMPLE_EXTENSIONS

package test

abstract class ReplacingScope
class Origin
class IntOrigin

interface EntryPoint<T> {
  val value: T
}

@DependencyGraph(ReplacingScope::class, excludes = [IntOrigin::class])
interface Graph {
  @Provides fun text(): String = "OK"
}

@MergeContributionsInIr
@DependencyGraph(ReplacingScope::class)
interface ReplacedGraph {
  @Provides fun number(): Int = 42
}

fun box(): String {
  val replaced = createGraph<ReplacedGraph>() as EntryPoint<*>
  assertEquals(42, replaced.value)
  return createGraph<Graph>().value
}
