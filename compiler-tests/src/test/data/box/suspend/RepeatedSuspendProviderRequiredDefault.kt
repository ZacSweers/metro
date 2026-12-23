// ENABLE_SUSPEND_PROVIDERS
// OPTIONAL_DEPENDENCY_BEHAVIOR: REQUIRE_OPTIONAL_BINDING

@BindingContainer
object Bindings {
  // Both inputs are required. The Kotlin default doesn't reserve another provider.
  @Provides suspend fun pair(first: Int = 0, second: Int): String = "$first/$second"
}

private var calls = 0

@DependencyGraph(bindingContainers = [Bindings::class])
interface Graph {
  val pair: SuspendProvider<String>

  @Provides suspend fun next(): Int = ++calls
}

fun box(): String = runBlocking {
  calls = 0
  assertEquals("1/2", createGraph<Graph>().pair())
  "OK"
}
