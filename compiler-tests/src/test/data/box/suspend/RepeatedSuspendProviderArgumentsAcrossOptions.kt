// ENABLE_SUSPEND_PROVIDERS

// MODULE: lib
@BindingContainer
object Providers {
  // The producer gives each default its own slot.
  @Provides suspend fun pair(first: Int = 0, second: Int = 0): String = "$first/$second"
}

// MODULE: main(lib)
// OPTIONAL_DEPENDENCY_BEHAVIOR: DISABLED
private var calls = 0

@DependencyGraph(bindingContainers = [Providers::class])
interface Graph {
  val pair: SuspendProvider<String>

  @Provides suspend fun next(): Int = ++calls
}

fun box(): String {
  calls = 0
  val provider = createGraph<Graph>().pair
  assertEquals(0, calls)
  return runBlocking {
    assertEquals("1/2", provider())
    "OK"
  }
}
