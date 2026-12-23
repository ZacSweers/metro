// RUN_PIPELINE_TILL: BACKEND

// The first argument grows to more than 1,000 nodes before all three arguments settle.
typealias Tri<T> = Triple<T, T, T>
typealias Wide<T> = Tri<Tri<Tri<T>>>

@Inject class Node<A, B, C>(val next: () -> Node<Wide<B>, Wide<C>, String>)

@DependencyGraph
interface AppGraph {
  val root: Node<Int, Int, Int>
}
