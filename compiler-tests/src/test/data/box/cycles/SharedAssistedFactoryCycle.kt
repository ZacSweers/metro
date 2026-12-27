@AssistedInject class Product(@Assisted val name: String, val factory: First)

@AssistedFactory
interface First {
  fun create(name: String): Product
}

@AssistedFactory
interface Second {
  fun create(name: String): Product
}

@DependencyGraph
interface Graph {
  val first: First
  val second: Second
}

fun box(): String {
  val graph = createGraph<Graph>()
  val product = graph.second.create("second")
  assertSame(graph.first, product.factory)
  val next = product.factory.create("first")
  assertSame(graph.first, next.factory)
  assertEquals("first", next.name)
  return "OK"
}
