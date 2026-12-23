// RUN_PIPELINE_TILL: BACKEND

// The first argument grows by forty layers twice before the provider closes the cycle.
typealias Five<T> = List<List<List<List<List<T>>>>>
typealias Ten<T> = Five<Five<T>>
typealias Forty<T> = Ten<Ten<Ten<Ten<T>>>>

@Inject class Node<A, B, C>(val next: () -> Node<Forty<B>, Forty<C>, String>)

@DependencyGraph
interface AppGraph {
  val root: Node<Int, Int, Int>
}
