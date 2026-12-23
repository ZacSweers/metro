// RUN_PIPELINE_TILL: FIR2IR
// RENDER_IR_DIAGNOSTICS_FULL_TEXT

// The direct request resets Y. The bridge puts X back into Y and repeats the growth.
typealias Tri<T> = Triple<T, T, T>
typealias Wide<T> = Tri<Tri<Tri<T>>>
typealias Huge<T> = Wide<Wide<T>>

@Inject class Node<X, Y>(val next: () -> Node<Huge<Y>, String>, val bridge: () -> Bridge<X>)
@Inject class Bridge<T>(val via: Node<Int, T>)

@DependencyGraph
interface <!METRO_ERROR!>AppGraph<!> {
  val root: Node<Int, Int>
}
