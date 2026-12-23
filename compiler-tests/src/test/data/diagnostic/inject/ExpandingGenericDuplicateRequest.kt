// RUN_PIPELINE_TILL: FIR2IR
// RENDER_IR_DIAGNOSTICS_FULL_TEXT

// The second request must see the same rejection as the first one.
@Inject class Node<T>(val first: Node<List<T>>, val second: Node<List<T>>)

@DependencyGraph
interface <!METRO_ERROR!>AppGraph<!> {
  val root: Node<Int>
}
