// RUN_PIPELINE_TILL: BACKEND
// ENABLE_SUSPEND_PROVIDERS

// The child asks whether Cache needs suspension before the parent graph is sealed.
abstract class ParentScope private constructor()

@SingleIn(ParentScope::class)
@Inject
class Cache(val root: Node<Int>)

@Inject class Node<T>(val next: Node<List<T>>)

@GraphExtension
interface ChildGraph {
  val cache: Cache
}

@DependencyGraph(ParentScope::class)
interface ParentGraph {
  val child: ChildGraph

  @Provides fun stop(): Node<List<List<List<List<Int>>>>> = error("unused")
}
