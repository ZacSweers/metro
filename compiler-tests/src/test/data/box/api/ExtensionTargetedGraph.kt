// WITH_SAMPLE_EXTENSIONS

package test

abstract class ChildScope

interface EntryPoint<T> {
  val value: T
}

@DependencyGraph(ChildScope::class)
interface OtherGraph

@DependencyGraph(ChildScope::class)
interface Child<T> {
  @DependencyGraph.Factory
  fun interface Factory {
    fun create(@Provides value: String): Child<String>
  }
}

fun box(): String {
  assertFalse(createGraph<OtherGraph>() is EntryPoint<*>)
  return createGraphFactory<Child.Factory>().create("OK").value
}
