// WITH_SAMPLE_EXTENSIONS

package test

abstract class TypedScope

@MergeContributionsInIr
@DependencyGraph(TypedScope::class)
interface EntryPoint<T> {
  val value: T

  @DependencyGraph.Factory
  fun interface Factory {
    fun create(@Provides value: String): EntryPoint<String>
  }
}

fun box(): String = createGraphFactory<EntryPoint.Factory>().create("OK").value
