// WITH_SAMPLE_EXTENSIONS
// RUN_PIPELINE_TILL: FIR2IR
// RENDER_IR_DIAGNOSTICS_FULL_TEXT

package test

abstract class TypedScope

interface EntryPoint<T>

interface Intermediate<T> : EntryPoint<T>

@MergeContributionsInIr
@DependencyGraph(TypedScope::class)
interface <!DEPENDENCY_GRAPH_ERROR!>Graph<!> : Intermediate<Int>
