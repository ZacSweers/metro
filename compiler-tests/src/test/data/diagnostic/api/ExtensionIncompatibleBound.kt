// WITH_SAMPLE_EXTENSIONS
// RENDER_DIAGNOSTICS_FULL_TEXT

package test

abstract class TypedScope

interface EntryPoint<T : Number>

@DependencyGraph(TypedScope::class)
interface <!DEPENDENCY_GRAPH_ERROR!>Graph<!>
