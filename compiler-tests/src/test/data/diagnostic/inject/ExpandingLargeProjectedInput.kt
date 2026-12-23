// RUN_PIPELINE_TILL: FIR2IR
// RENDER_IR_DIAGNOSTICS_FULL_TEXT

// The first substitution would copy each of the 729 leaves another 729 times.
typealias Tri<T> = Triple<T, T, T>
typealias Wide<T> = Tri<Tri<Tri<T>>>
typealias Huge<T> = Wide<Wide<T>>

@Inject class Node<T>(val next: Box<Node<Huge<T>>>)
@Inject class Box<T>(val value: () -> T)

@DependencyGraph
interface <!METRO_ERROR!>AppGraph<!> {
  val root: Node<Huge<Int>>
}
