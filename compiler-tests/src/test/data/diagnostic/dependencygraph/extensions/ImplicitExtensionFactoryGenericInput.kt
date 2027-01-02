// RENDER_DIAGNOSTICS_FULL_TEXT

@GraphExtension interface Child

@DependencyGraph
interface Parent<T> {
  fun create(<!GRAPH_CREATORS_ERROR!>value<!>: T): Child
}
