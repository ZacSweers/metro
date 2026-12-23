// RUN_PIPELINE_TILL: FIR2IR
// RENDER_IR_DIAGNOSTICS_FULL_TEXT

// A wrapped argument feeds back into its original position through B.
typealias Tri<T> = Triple<T, T, T>
typealias Wide<T> = Tri<Tri<Tri<T>>>

@Inject class Node<A, B, C>(val next: () -> Node<Wide<B>, A, C>)

@DependencyGraph
interface <!METRO_ERROR!>AppGraph<!> {
  val root: Node<Int, Int, Int>
}
