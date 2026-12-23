// RUN_PIPELINE_TILL: FIR2IR
// RENDER_IR_DIAGNOSTICS_FULL_TEXT

@Suppress("MEMBERS_INJECT_WARNING")
@Inject
class Node<T> {
  @Inject lateinit var next: Node<List<T>>
}

@DependencyGraph
interface <!METRO_ERROR!>AppGraph<!> {
  val root: Node<Int>
}
