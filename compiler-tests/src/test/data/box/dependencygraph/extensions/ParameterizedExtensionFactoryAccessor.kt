@GraphExtension
interface ChildGraph {
  val string: String

  @GraphExtension.Factory
  interface Factory<T> {
    fun create(@Provides value: T): ChildGraph
  }
}

@DependencyGraph
interface AppGraph {
  val child: ChildGraph.Factory<String>
}

fun box(): String {
  val graph = createGraph<AppGraph>()
  assertEquals("hello", graph.child.create("hello").string)
  return "OK"
}
