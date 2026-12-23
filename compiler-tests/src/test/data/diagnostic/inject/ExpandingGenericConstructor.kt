// RUN_PIPELINE_TILL: FIR2IR
// RENDER_IR_DIAGNOSTICS_FULL_TEXT

@Inject class Node<T>(val next: Node<List<T>>)

@DependencyGraph
interface <!METRO_ERROR!>AppGraph<!> {
  val root: Node<Int>
}
