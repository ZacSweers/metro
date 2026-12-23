// ENABLE_SUSPEND_PROVIDERS
// LANGUAGE: +ContextParameters

// MODULE: lib
@BindingContainer
class Bindings(private val suffix: String) {
  // The helper keeps both receivers and shares one provider for the regular Int arguments.
  @Provides
  context(prefix: Int)
  private suspend fun Int.pair(first: Int, separator: String = "/", second: Int): CharSequence =
    "$prefix$this$first$separator$second$suffix"
}

// MODULE: main(lib)
private var calls = 0

@DependencyGraph
interface Graph {
  val pair: SuspendProvider<CharSequence>

  @Provides suspend fun next(): Int = ++calls

  @DependencyGraph.Factory
  fun interface Factory {
    fun create(@Includes bindings: Bindings): Graph
  }
}

fun box(): String {
  calls = 0
  val provider = createGraphFactory<Graph.Factory>().create(Bindings("!")).pair
  assertEquals(0, calls)
  return runBlocking {
    assertEquals("123/4!", provider().toString())
    "OK"
  }
}
