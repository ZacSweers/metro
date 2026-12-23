// RUN_PIPELINE_TILL: FIR2IR
// RENDER_IR_DIAGNOSTICS_FULL_TEXT
// ENABLE_DERIVED_BINDINGS

@Inject class Node<T>(val link: Link<T>)
@Inject class Link<T>(val next: Node<List<T>>)

@DependencyGraph
interface <!METRO_ERROR!>AppGraph<!> {
  val root: Node<Int>
}
