// RUN_PIPELINE_TILL: FIR2IR
// RENDER_IR_DIAGNOSTICS_FULL_TEXT

// Both branches triple the argument. Report the class once and omit the expanded types.
class Other<A, B, C>

@Inject
class Node<T>(
  val left: Node<Triple<T, T, T>>,
  val right: Node<Other<T, T, T>>,
)

@DependencyGraph
interface <!METRO_ERROR!>AppGraph<!> {
  val root: Node<Int>
}
