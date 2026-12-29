// RUN_PIPELINE_TILL: FIR2IR
// RENDER_IR_DIAGNOSTICS_FULL_TEXT
// PARENT_BINDING_OVERRIDE_SEVERITY: ERROR

// ChildGraph overrides ParentGraph's binding. GrandchildGraph declares nothing, so the override is
// reported once, on ChildGraph.

@DependencyGraph
interface ParentGraph {
  val string: String

  @Provides fun provideString(): String = "parent"

  val childGraph: ChildGraph
}

@GraphExtension
interface ChildGraph {
  val string: String

  @Provides fun <!PARENT_BINDING_OVERRIDE_ERROR!>provideString<!>(): String = "child"

  val grandchildGraph: GrandchildGraph
}

@GraphExtension
interface GrandchildGraph {
  val string: String
}
