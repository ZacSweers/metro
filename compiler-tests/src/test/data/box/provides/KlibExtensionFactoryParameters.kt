// MODULE: lib
@BindingContainer
class Bindings(private val suffix: String) {
  // create() puts the extension receiver before the instance.
  @Provides
  private fun Int.message(@Named("label") label: String): CharSequence = "$this$label$suffix"
}

// MODULE: main(lib)
// ENABLE_KLIB_PARAMS_CHECK
// PATCH_KLIB_PARAMS: false
@DependencyGraph
interface Graph {
  val message: CharSequence

  @Provides fun value(): Int = 1

  @Provides @Named("label") fun label(): String = "item"

  @DependencyGraph.Factory
  fun interface Factory {
    fun create(@Includes bindings: Bindings): Graph
  }
}

fun box(): String {
  val graph = createGraphFactory<Graph.Factory>().create(Bindings("!"))
  assertEquals("1item!", graph.message.toString())
  return "OK"
}
