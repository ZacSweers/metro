// RUN_PIPELINE_TILL: FIR2IR
// RENDER_IR_DIAGNOSTICS_FULL_TEXT
// PARENT_BINDING_OVERRIDE_SEVERITY: ERROR

interface Marker

@DependencyGraph
interface ParentGraph {
  val marker: Marker
  val child: ChildGraph

  @DependencyGraph.Factory
  interface Factory {
    fun create(@Includes marker: Marker): ParentGraph
  }
}

@GraphExtension
interface ChildGraph {
  @Provides fun <!PARENT_BINDING_OVERRIDE_ERROR!>provideMarker<!>(): Marker = object : Marker {}
}
