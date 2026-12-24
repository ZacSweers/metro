// RUN_PIPELINE_TILL: BACKEND
// ENABLE_DERIVED_BINDINGS

// The provider adds four List layers around a bound supplied by the container.
@Inject class Node<T>(val next: Node<List<T>>)

@BindingContainer
class Terminal<A> {
  @Provides fun <B : A> terminal(): Node<List<List<List<List<B>>>>> = error("unused")
}

@DependencyGraph
interface AppGraph {
  val root: Node<Int>

  @DependencyGraph.Factory
  interface Factory {
    fun create(@Includes terminal: Terminal<List<List<List<List<List<Int>>>>>>): AppGraph
  }
}
