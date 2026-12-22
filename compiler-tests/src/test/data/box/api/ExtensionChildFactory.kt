// WITH_SAMPLE_EXTENSIONS

package test

abstract class ChildScope

interface EntryPoint<T> {
  val value: T
}

@GraphExtension(ChildScope::class)
interface Child<T> {
  @GraphExtension.Factory
  fun interface Factory {
    fun create(@Provides text: String): Child<String>
  }
}

@DependencyGraph
interface Parent<T> {
  val childFactory: Child.Factory
}

fun box(): String {
  val child = createGraph<Parent<Int>>().childFactory.create("OK")
  assertEquals("OK", (child as EntryPoint<*>).value)
  return "OK"
}
