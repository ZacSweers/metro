// MODULE: lib
// FILE: Library.kt
package test

@GraphExtension
interface ChildGraph {
  val input: String
  val count: Int
}

interface ChildGraphProvider {
  fun createChild(@Provides input: String): ChildGraph
}

// MODULE: main(lib)
// FILE: Main.kt
package test

@DependencyGraph
interface ParentGraph : ChildGraphProvider {
  @Provides fun provideCount(): Int = 3
}

fun box(): String {
  val child = createGraph<ParentGraph>().createChild("hello")
  assertEquals("hello", child.input)
  assertEquals(3, child.count)
  return "OK"
}
