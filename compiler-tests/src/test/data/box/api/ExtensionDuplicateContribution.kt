// WITH_SAMPLE_EXTENSIONS

package test

abstract class DuplicateScope

interface EntryPoint<T> {
  val value: T
}

@DependencyGraph(DuplicateScope::class)
interface Graph {
  @Provides fun text(): String = "OK"
}

fun box(): String = createGraph<Graph>().value
