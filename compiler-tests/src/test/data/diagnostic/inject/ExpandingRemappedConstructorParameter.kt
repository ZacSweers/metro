// RUN_PIPELINE_TILL: FIR2IR
// RENDER_IR_DIAGNOSTICS_FULL_TEXT

// The direct Node request settles. The sibling unwraps A and feeds the larger B back to Node.
@Inject class Node<A, B>(val next: () -> Node<Node<Int, List<B>>, String>, val sibling: () -> A)

@DependencyGraph
interface <!METRO_ERROR!>AppGraph<!> {
  val root: Node<Int, Int>

  @Provides fun int(): Int = 0
}
