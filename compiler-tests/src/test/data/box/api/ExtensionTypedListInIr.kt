// WITH_SAMPLE_EXTENSIONS

package test

abstract class TypedListScope

interface EntryPoint<T> {
  val value: T
}

@MergeContributionsInIr
@DependencyGraph(TypedListScope::class)
interface Graph {
  @Provides fun values(): List<String?> = listOf("OK", null)
}

fun box(): String {
  val entry = createGraph<Graph>() as EntryPoint<*>
  assertEquals(listOf("OK", null), entry.value)
  return "OK"
}
