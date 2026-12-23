// RUN_PIPELINE_TILL: BACKEND
// ENABLE_DERIVED_BINDINGS

// A provider intercepts the bridge after the argument has grown on one trip through it.
typealias Tri<T> = Triple<T, T, T>
typealias Wide<T> = Tri<Tri<Tri<T>>>

@Inject class Node<X, Y>(val next: () -> Node<Wide<Y>, String>, val bridge: Bridge<X>)
@Inject class Bridge<T>(val via: () -> Node<Int, T>)

@DependencyGraph
interface AppGraph {
  val root: Node<Int, Int>

  @Provides fun <T> stop(): Bridge<Tri<Wide<T>>> = error("unused")
}
