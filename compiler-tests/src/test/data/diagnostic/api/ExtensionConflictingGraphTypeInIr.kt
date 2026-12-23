// WITH_SAMPLE_EXTENSIONS
// RUN_PIPELINE_TILL: FIR2IR
// RENDER_IR_DIAGNOSTICS_FULL_TEXT

package test

abstract class TypedScope

interface EntryPoint<T> : Graph<T>

@MergeContributionsInIr
@DependencyGraph(TypedScope::class)
interface <!DEPENDENCY_GRAPH_ERROR!>Graph<!><T> {
  @DependencyGraph.Factory
  fun interface Factory {
    fun create(): Graph<Int>
  }
}
