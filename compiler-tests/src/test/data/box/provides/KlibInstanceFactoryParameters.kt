// MODULE: lib
class Product(val first: String, val second: String, val label: String)

@BindingContainer
class Bindings(private val suffix: String) {
  @Provides
  fun make(
    @Named("key") first: String,
    @Named("key") second: String,
    @Named("label") label: String,
  ): Product = Product(first, second + suffix, label)
}

// MODULE: main(lib)
// ENABLE_KLIB_PARAMS_CHECK
// PATCH_KLIB_PARAMS: false
@DependencyGraph
interface Graph {
  val product: Product

  @Provides @Named("key") fun value(): String = "item"

  @Provides @Named("label") fun label(): String = "label"

  @DependencyGraph.Factory
  fun interface Factory {
    fun create(@Includes bindings: Bindings): Graph
  }
}

fun box(): String {
  val item = createGraphFactory<Graph.Factory>().create(Bindings("!")).product
  assertEquals("item", item.first)
  assertEquals("item!", item.second)
  assertEquals("label", item.label)
  return "OK"
}
