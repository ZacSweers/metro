// RUN_PIPELINE_TILL: FIR2IR
// RENDER_IR_DIAGNOSTICS_FULL_TEXT
// PARALLEL_THREADS: 4

@DependencyGraph
interface <!GRAPH_DEPENDENCY_CYCLE!>CyclicGraph<!> {
  val number: Int

  @Provides fun number(value: Int): Int = value
}

// A fatal cycle in another root must leave this diagnostic intact.
@DependencyGraph
interface MissingBindingGraph {
  val <!MISSING_BINDING!>text<!>: String
}
