// RUN_PIPELINE_TILL: FIR2IR
// RENDER_IR_DIAGNOSTICS_FULL_TEXT

// The rotation closes its own cycle. The other dependency still grows.
typealias Tri<T> = Triple<T, T, T>
typealias Wide<T> = Tri<Tri<Tri<T>>>

@Inject class Node<A, B, C>(val next: () -> Node<Wide<B>, C, B>, val sibling: Loop<Int>)
@Inject class Loop<T>(val next: Loop<List<T>>)

@DependencyGraph
interface <!METRO_ERROR!>AppGraph<!> {
  val root: Node<Int, Int, Wide<Int>>
}
