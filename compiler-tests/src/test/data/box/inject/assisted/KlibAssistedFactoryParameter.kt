// MODULE: lib
@AssistedInject
class KlibAssisted(@Assisted val input: String, @Named("key") val value: String) {
  @AssistedFactory
  fun interface Factory {
    fun create(input: String): KlibAssisted
  }
}

// MODULE: main(lib)
// ENABLE_KLIB_PARAMS_CHECK
@DependencyGraph
interface Graph {
  val factory: KlibAssisted.Factory

  @Provides @Named("key") fun value(): String = "qualified"

  @Provides fun other(): String = "other"
}

fun box(): String {
  val item = createGraph<Graph>().factory.create("input")
  assertEquals("input", item.input)
  assertEquals("qualified", item.value)
  return "OK"
}
