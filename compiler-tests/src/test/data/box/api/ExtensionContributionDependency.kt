// MODULE: lib
// FILE: EntryPoint.kt
package test

interface EntryPoint<T> {
  val value: T
}

// MODULE: main(lib)
// WITH_SAMPLE_EXTENSIONS
// FILE: Graph.kt
package test

abstract class TypedScope

@MergeContributionsInIr
@DependencyGraph(TypedScope::class)
interface Graph {
  @Provides fun text(): String = "OK"
}

fun box(): String {
  assertEquals("OK", (createGraph<Graph>() as EntryPoint<*>).value)
  return "OK"
}
