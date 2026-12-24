// RUN_PIPELINE_TILL: BACKEND

// Link always carries the same deep argument. Only Node's first argument grows.
typealias Five<T> = List<List<List<List<List<T>>>>>
typealias Ten<T> = Five<Five<T>>
typealias Forty<T> = Ten<Ten<Ten<Ten<T>>>>

@Inject class Node<T>(val link: Link<T, Forty<Int>>)
@Inject class Link<T, U>(val next: Node<List<T>>)

@DependencyGraph
interface AppGraph {
  val root: Node<Int>

  @Provides fun terminal(): Node<List<List<Int>>> = error("unused")
}
