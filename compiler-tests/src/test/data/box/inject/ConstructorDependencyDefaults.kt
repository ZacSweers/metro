// METRO_JVM_ONLY
// DEFER_JVM_ALLOCATION
// OPTIONAL_DEPENDENCY_BEHAVIOR: DEFAULT

var created = 0

@Inject class Item {
  val id = ++created
}

// The default sees both supplied items and the first argument retains its identity.
@Inject class Basket(val first: Item, val label: String = "${first.id}/$created", val last: Item) {
  companion object {
    val createdAtInit = created
  }
}

@DependencyGraph
interface Graph {
  val basket: Basket
}

fun box(): String {
  val graph = createGraph<Graph>()
  val basket = graph.basket
  assertEquals(0, Basket.createdAtInit)
  assertNotSame(basket.first, basket.last)
  assertEquals("1/2", basket.label)
  assertEquals("3/4", graph.basket.label)
  return "OK"
}
