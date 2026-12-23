// WITH_SAMPLE_EXTENSIONS
// RENDER_DIAGNOSTICS_FULL_TEXT

package test

abstract class GraphParameterScope

interface EntryPoint<T>

@DependencyGraph(GraphParameterScope::class)
interface <!DEPENDENCY_GRAPH_ERROR!>Graph<!>
