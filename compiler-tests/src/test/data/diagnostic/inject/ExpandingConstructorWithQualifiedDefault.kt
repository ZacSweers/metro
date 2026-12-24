// RUN_PIPELINE_TILL: BACKEND

// The qualified parameter uses its default. Only the unqualified dependency keeps growing.
typealias Five<T> = List<List<List<List<List<T>>>>>
typealias Ten<T> = Five<Five<T>>
typealias Forty<T> = Ten<Ten<Ten<Ten<T>>>>

@Inject
class Node<T>(
  val next: Node<List<T>>,
  @param:Named("optional") val unused: Node<Forty<T>> = error("unused"),
)

@DependencyGraph
interface AppGraph {
  val root: Node<Int>

  @Provides fun terminal(): Node<List<List<Int>>> = error("unused")
}
