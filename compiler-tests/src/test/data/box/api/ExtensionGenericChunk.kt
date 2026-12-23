// WITH_SAMPLE_EXTENSIONS
// MERGED_SUPERTYPE_CHUNK_SIZE: 2

package test

abstract class GraphParameterScope

interface EntryPoint<T> {
  val value: List<T>
}

@ContributesTo(GraphParameterScope::class) interface A
@ContributesTo(GraphParameterScope::class) interface B
@ContributesTo(GraphParameterScope::class) interface C

@MergeContributionsInIr
@DependencyGraph(GraphParameterScope::class)
interface Graph<T : CharSequence> {
  @Provides fun values(): List<T> = emptyList()
}

fun box(): String {
  val graph = createGraph<Graph<String>>()
  assertTrue((graph as EntryPoint<*>).value.isEmpty())
  return "OK"
}
