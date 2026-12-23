// RUN_PIPELINE_TILL: BACKEND

// The arguments shift three times before the provider closes a cycle.
@Inject class Node<A, B, C>(val next: () -> Node<List<B>, List<C>, String>)

@DependencyGraph
interface AppGraph {
  val root: Node<String, String, List<String>>
}
