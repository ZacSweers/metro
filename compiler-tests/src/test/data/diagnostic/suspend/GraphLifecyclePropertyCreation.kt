// ENABLE_SUSPEND_PROVIDERS
// RUN_PIPELINE_TILL: FIR2IR
// RENDER_IR_DIAGNOSTICS_FULL_TEXT

// A property accessor can't suspend, so it can't create a child whose init suspends. A factory-less
// child can also be created by a suspend parent function, so IR checks how it is created.
@GraphExtension interface <!DEPENDENCY_GRAPH_ERROR!>Child<!> : CloseableGraph {
  @OnGraphInit suspend fun start() {}
}
@DependencyGraph interface Parent : CloseableGraph {
  val child: Child
}
