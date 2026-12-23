// ENABLE_SUSPEND_PROVIDERS

// create() stores the extension receiver before the graph instance. The call takes the graph first.
private var calls = 0

@DependencyGraph
interface Graph {
  val pair: SuspendProvider<CharSequence>

  @Provides fun prefix(): String = "items"

  @Provides suspend fun next(): Int = ++calls

  @Provides suspend fun String.pair(left: Int, right: Int): CharSequence = "$this $left $right"
}

fun box(): String {
  calls = 0
  val provider = createGraph<Graph>().pair
  assertEquals(0, calls)

  return runBlocking {
    assertEquals("items 1 2", provider().toString())
    "OK"
  }
}
