// WITH_SAMPLE_EXTENSIONS

package test

abstract class GraphParameterScope

interface EntryPoint<T> {
  val value: T
}

@MergeContributionsInIr
@DependencyGraph(GraphParameterScope::class)
interface Graph<T> {
  @Provides fun fallback(): T = error("The dynamic binding should win")
}

@BindingContainer object Strings {
  @Provides fun value(): String = "OK"
}

@BindingContainer object Numbers {
  @Provides fun value(): Int = 42
}

fun box(): String {
  val text = createDynamicGraph<Graph<String>>(Strings) as EntryPoint<*>
  val number = createDynamicGraph<Graph<Int>>(Numbers) as EntryPoint<*>
  assertEquals("OK", text.value)
  assertEquals(42, number.value)
  return "OK"
}
