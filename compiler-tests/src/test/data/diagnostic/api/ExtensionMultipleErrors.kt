// WITH_SAMPLE_EXTENSIONS
// RENDER_DIAGNOSTICS_FULL_TEXT

package test

abstract class MultipleTargetsScope

@DependencyGraph(MultipleTargetsScope::class)
interface <!DEPENDENCY_GRAPH_ERROR, DEPENDENCY_GRAPH_ERROR!>Graph<!>
