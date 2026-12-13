interface Marker

@DependencyGraph
interface ParentGraph {
  val child: ChildGraph

  @DependencyGraph.Factory
  interface Factory {
    fun create(@Includes marker: Marker): ParentGraph
  }
}

@GraphExtension
interface ChildGraph {
  val marker: Marker
}

fun box(): String {
  val marker = object : Marker {}
  val parent = createGraphFactory<ParentGraph.Factory>().create(marker)
  assertSame(marker, parent.child.marker)
  return "OK"
}
