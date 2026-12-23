// WITH_SAMPLE_EXTENSIONS

package test

abstract class ChildScope

interface EntryPoint<T> {
  val value: T
}

@GraphExtension(ChildScope::class)
interface Child<T>

@DependencyGraph
interface Parent<T> {
  val child: Child<String>

  @Provides fun text(): String = "OK"
}

fun box(): String {
  val child = createGraph<Parent<Int>>().child
  assertEquals("OK", (child as EntryPoint<*>).value)
  return "OK"
}
