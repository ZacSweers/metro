// WITH_SAMPLE_EXTENSIONS

package test

abstract class ReplacingScope
class Origin
class IntOrigin

interface EntryPoint<T> {
  val value: T
}

@DependencyGraph(ReplacingScope::class)
interface Graph {
  @Provides fun number(): Int = 42
}

@MergeContributionsInIr
@DependencyGraph(ReplacingScope::class, excludes = [IntOrigin::class])
interface OriginalGraph {
  @Provides fun text(): String = "OK"
}

fun box(): String {
  assertEquals(42, createGraph<Graph>().value)
  val original = createGraph<OriginalGraph>() as EntryPoint<*>
  assertEquals("OK", original.value)
  return "OK"
}
