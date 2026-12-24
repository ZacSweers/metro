// RUN_PIPELINE_TILL: BACKEND
// ENABLE_DERIVED_BINDINGS

// The second edge discards X. The first edge stops at two lists.
typealias Tri<T> = Triple<T, T, T>

@Inject
class Node<X, Y>(
  val grow: () -> Node<List<X>, Y>,
  val reset: () -> Node<Tri<Tri<Y>>, Tri<Tri<Tri<Int>>>>,
)

@DependencyGraph
interface AppGraph {
  val root: Node<String, Int>

  @Provides fun <T, U> stop(): Node<List<List<T>>, U> = error("unused")
}
