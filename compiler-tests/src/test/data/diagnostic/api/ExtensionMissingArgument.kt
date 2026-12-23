// WITH_SAMPLE_EXTENSIONS
// RENDER_DIAGNOSTICS_FULL_TEXT

package test

abstract class RawScope

interface EntryPoint<T>

@DependencyGraph(RawScope::class)
interface <!DEPENDENCY_GRAPH_ERROR!>Graph<!>
