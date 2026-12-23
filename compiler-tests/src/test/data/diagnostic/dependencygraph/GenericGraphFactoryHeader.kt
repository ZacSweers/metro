// RUN_PIPELINE_TILL: BACKEND

// FIR checks that generating Graph.Impl doesn't re-enter supertype resolution.
fun interface Creator {
  fun create(@Provides value: String): Graph<String>
  fun empty(): Graph<String> = create("")
}

@DependencyGraph
interface Graph<T> {
  val value: T

  @DependencyGraph.Factory
  fun interface Factory : Creator
}
