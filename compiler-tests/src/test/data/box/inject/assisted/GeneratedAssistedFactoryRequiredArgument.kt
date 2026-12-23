// GENERATE_ASSISTED_FACTORIES
// OPTIONAL_DEPENDENCY_BEHAVIOR: REQUIRE_OPTIONAL_BINDING

@AssistedInject
class Product(
  val count: Int,
  // The caller must supply this argument. Only the constructor can read count here.
  @Assisted val name: String = count.toString(),
  @Assisted @OptionalBinding val label: String = "label: $name",
)

@DependencyGraph
interface Graph {
  val factory: Product.Factory
  @Provides fun count(): Int = 1
}

fun box(): String {
  val product = createGraph<Graph>().factory.create("given")
  assertEquals("label: given", product.label)
  assertEquals("label: 2", Product(2).label)
  return "OK"
}
