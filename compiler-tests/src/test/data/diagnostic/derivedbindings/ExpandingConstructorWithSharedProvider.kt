// RUN_PIPELINE_TILL: BACKEND
// ENABLE_DERIVED_BINDINGS

// The shorter route through Shared reaches the second Encoder first.
class Encoder<T>
@Inject class Node<T>(val next: Node<List<T>>, val encoder: () -> Encoder<T>)
@Inject class Start(val second: Shared)
@Inject class Shared(val encoder: Encoder<List<List<Int>>>)
@Inject class Root(val first: Encoder<List<Int>>, val second: Start)

@DependencyGraph
interface AppGraph {
  val root: Root

  @Provides fun <T> encoder(node: Node<T>): Encoder<T> = Encoder()

  @Provides fun stop(): Node<List<List<List<Int>>>> = error("unused")
}
