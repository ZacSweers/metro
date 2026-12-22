// WITH_SAMPLE_EXTENSIONS

package test

abstract class TypedScope

interface EntryPoint<T> {
  val value: T
}

interface Intermediate<T> : EntryPoint<T>

@MergeContributionsInIr
@DependencyGraph(TypedScope::class)
interface Graph : Intermediate<String> {
  @Provides fun text(): String = "OK"
}

fun box(): String = createGraph<Graph>().value
