// RUN_PIPELINE_TILL: BACKEND

// B and C swap positions. The first argument never feeds back into either one.
typealias Tri<T> = Triple<T, T, T>
typealias Wide<T> = Tri<Tri<Tri<T>>>

@Inject class Node<A, B, C>(val next: () -> Node<Wide<B>, C, B>)

@DependencyGraph
interface AppGraph {
  val root: Node<Int, Int, Wide<Int>>
}
