// RENDER_DIAGNOSTICS_FULL_TEXT
@GraphExtension
interface LoggedInGraph {
  @GraphExtension.Factory
  interface Factory {
    fun create(@Provides value: Long): LoggedInGraph
  }
}

// Not annotated with @GraphExtension.Factory, so LoggedInGraph.Factory must be used instead
interface PlainFactory {
  fun create(@Provides value: Long): LoggedInGraph
}

@DependencyGraph
interface AppGraph : LoggedInGraph.Factory, PlainFactory {
  // Ok - override from @GraphExtension.Factory
  override fun create(@Provides value: Long): LoggedInGraph

  // Bad - a function with parameters can't replace the extension's factory
  fun <!GRAPH_EXTENSION_FACTORY_REQUIRED!>createLoggedIn<!>(@Provides param: Long): LoggedInGraph
}

@DependencyGraph
interface AppGraph2 : PlainFactory {
  // Bad - override from non-@GraphExtension.Factory interface
  override fun <!GRAPH_EXTENSION_FACTORY_REQUIRED!>create<!>(@Provides value: Long): LoggedInGraph
}

@DependencyGraph
interface <!GRAPH_EXTENSION_FACTORY_REQUIRED!>AppGraph3<!> : PlainFactory {
  // Bad - inherits but undeclared from non-@GraphExtension.Factory interface
}
