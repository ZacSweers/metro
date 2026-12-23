// RUN_PIPELINE_TILL: FIR2IR
// ENABLE_SUSPEND_PROVIDERS

// Parent lookup finds the member injector in the cache populated by the constructor.
abstract class ParentScope private constructor()

@SingleIn(ParentScope::class)
@Inject
class Cache(val root: Node<Int>)

@Suppress("MEMBERS_INJECT_WARNING")
@Inject
class Node<T> {
  @Inject lateinit var next: Node<List<T>>
}

@GraphExtension
interface ChildGraph {
  val cache: Cache
}

@DependencyGraph(ParentScope::class)
interface <!METRO_ERROR!>ParentGraph<!> {
  val child: ChildGraph
}
