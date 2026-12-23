// RUN_PIPELINE_TILL: FIR2IR
// RENDER_IR_DIAGNOSTICS_FULL_TEXT

// The second argument masks depth growth while each step doubles the number of requests.
typealias Nested<T> = List<List<List<List<List<T>>>>>

@Inject
class Node<A, B>(
  val left: Node<List<A>, B>,
  val right: Node<Set<A>, B>,
)

@DependencyGraph
interface <!METRO_ERROR!>AppGraph<!> {
  val root: Node<Int, Nested<Nested<Nested<Nested<Nested<Int>>>>>>
}
