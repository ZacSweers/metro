// RUN_PIPELINE_TILL: BACKEND
// ENABLE_DERIVED_BINDINGS

// The terminal's T matches the entire Triple, so its pattern is smaller than some intermediate keys.
@Inject class Node<T>(val next: Node<List<T>>)

@DependencyGraph
interface AppGraph {
  val root: Node<Triple<String, Int, Long>>

  @Provides fun <T> terminal(): Node<List<List<List<List<T>>>>> = error("unused")
}
