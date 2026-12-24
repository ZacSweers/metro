// RUN_PIPELINE_TILL: BACKEND

// Two independent rotations copy their largest arguments at different points in the cycle.
@Inject
class Node<A, B, C, D, E, F, G, H, I>(
  val next: () -> Node<B, C, A, E, F, G, D, A, D>
)

@DependencyGraph
interface AppGraph {
  val root: Node<List<String>, String, String, String, List<String>, String, String, String, String>
}
