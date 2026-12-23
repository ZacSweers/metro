// WITH_SAMPLE_EXTENSIONS

package test

abstract class TypedListScope

interface EntryPoint<T> {
  val value: T
}

@DependencyGraph(TypedListScope::class)
interface Graph {
  @Provides fun values(): List<String?> = listOf("OK", null)
}

fun box(): String {
  val entry: EntryPoint<List<String?>> = createGraph<Graph>()
  assertEquals(listOf("OK", null), entry.value)
  return "OK"
}
