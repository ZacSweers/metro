// WITH_SAMPLE_EXTENSIONS
// RUN_PIPELINE_TILL: FIR2IR
// RENDER_IR_DIAGNOSTICS_FULL_TEXT

package test

abstract class ConflictingScope

interface EntryPoint<T>

@MergeContributionsInIr
@DependencyGraph(ConflictingScope::class)
interface <!DEPENDENCY_GRAPH_ERROR!>Graph<!>
