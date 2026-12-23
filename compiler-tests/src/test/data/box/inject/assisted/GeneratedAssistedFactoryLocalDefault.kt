// GENERATE_ASSISTED_FACTORIES

// MODULE: lib
interface Label {
  val text: String
}

@AssistedInject
class Product(
  @Assisted val name: String,
  val count: Int,
  @Assisted val label: Label = run {
    class Local(override val text: String) : Label
    Local(name)
  },
)

// MODULE: main(lib)
@DependencyGraph
interface Graph {
  val factory: Product.Factory
  @Provides fun count(): Int = 1
}

fun box(): String {
  val direct = Product("plain", 0)
  val factory = createGraph<Graph>().factory
  val generated = factory.create("generated")
  assertEquals("plain", direct.label.text)
  assertEquals("generated", generated.label.text)
  assertEquals(1, generated.count)
  assertSame(direct.label, factory.create("custom", direct.label).label)
  return "OK"
}
