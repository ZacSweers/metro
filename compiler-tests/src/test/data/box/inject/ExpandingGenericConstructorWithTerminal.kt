// The first four constructors grow the key. The graph supplies the fifth node.
class Node<T> {
  val depth: Int

  @Inject
  constructor(next: Node<List<T>>) {
    depth = next.depth + 1
  }

  constructor() {
    depth = 0
  }
}

@DependencyGraph
interface AppGraph {
  val root: Node<Int>

  @Provides fun terminal(): Node<List<List<List<List<Int>>>>> = Node()
}

fun box(): String {
  assertEquals(4, createGraph<AppGraph>().root.depth)
  return "OK"
}
