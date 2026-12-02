// RUN_PIPELINE_TILL: BACKEND
// RENDER_IR_DIAGNOSTICS_FULL_TEXT
// UNUSED_GRAPH_INPUTS_SEVERITY: WARN

@BindingContainer
class UnusedContainer

@GraphExtension
interface ChildGraph {
  val input: String
}

@DependencyGraph
interface AppGraph {
  fun createChild(
    @Provides input: String,
    <!UNUSED_GRAPH_INPUT_WARNING!>@Provides count: Int<!>,
    <!UNUSED_GRAPH_INPUT_WARNING!>@Includes container: UnusedContainer<!>,
  ): ChildGraph
}
