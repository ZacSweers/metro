// ENABLE_SUSPEND_PROVIDERS
// RUN_PIPELINE_TILL: FIR2IR
// RENDER_IR_DIAGNOSTICS_FULL_TEXT

// A non-suspend function can't create a child whose init suspends.
@GraphExtension interface <!DEPENDENCY_GRAPH_ERROR!>Child<!> : CloseableGraph {
  @OnGraphInit suspend fun start() {}
}
@DependencyGraph interface Parent : CloseableGraph {
  fun createChild(@Provides name: String): Child
}
