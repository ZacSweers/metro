// ENABLE_SUSPEND_PROVIDERS

// MODULE: lib
@BindingContainer
object Providers {
  // The consumer calls the generated helper. The middle argument keeps its own default.
  @Provides
  private suspend fun pair(first: Int, separator: String = "/", second: Int): CharSequence =
    "$first$separator$second"
}

// MODULE: main(lib)
private var calls = 0

@DependencyGraph(bindingContainers = [Providers::class])
interface Graph {
  val pair: SuspendProvider<CharSequence>

  @Provides suspend fun next(): Int = ++calls
}

fun box(): String {
  calls = 0
  val provider = createGraph<Graph>().pair
  assertEquals(0, calls)

  return runBlocking {
    assertEquals("1/2", provider().toString())
    assertEquals("3/4", provider().toString())
    "OK"
  }
}
