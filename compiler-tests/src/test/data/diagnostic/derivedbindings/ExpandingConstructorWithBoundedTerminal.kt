// RUN_PIPELINE_TILL: BACKEND
// ENABLE_DERIVED_BINDINGS

// Both branches reach the provider's bound after five substitutions.
@Inject class Node<T>(val left: Node<List<T>>, val right: Node<Set<T>>)

@DependencyGraph
interface AppGraph {
  val root: Node<Int>

  @Provides
  fun <T : Collection<Collection<Collection<Collection<Collection<Int>>>>>> terminal(): Node<T> =
    error("unused")
}
