// RUN_PIPELINE_TILL: BACKEND
// ENABLE_DERIVED_BINDINGS

// Every path stops after eleven layers. Together they make 2,046 growing class requests.
typealias Five<T> = Collection<Collection<Collection<Collection<Collection<T>>>>>

@Inject class Node<T>(val left: Node<List<T>>, val right: Node<Set<T>>)

@DependencyGraph
interface AppGraph {
  val root: Node<Int>

  @Provides fun <T : Collection<Five<Five<Int>>>> terminal(): Node<T> = error("unused")
}
