// RUN_PIPELINE_TILL: BACKEND

// The wrapper returns Node. Its first argument can grow, then Y and Z keep swapping.
typealias Tri<T> = Triple<T, T, T>
typealias Wide<T> = Tri<Tri<Tri<T>>>

@Inject class Node<X, Y, Z>(val next: Box<Node<Wide<Y>, Z, Y>>)
@Inject class Box<T>(val value: () -> T)

@DependencyGraph
interface AppGraph {
  val root: Node<Int, Int, Wide<Int>>
}
