// WITH_SAMPLE_EXTENSIONS
// RENDER_DIAGNOSTICS_FULL_TEXT

package test

abstract class ConflictingScope

interface EntryPoint<T>

@DependencyGraph(ConflictingScope::class)
interface <!DEPENDENCY_GRAPH_ERROR!>Graph<!>
