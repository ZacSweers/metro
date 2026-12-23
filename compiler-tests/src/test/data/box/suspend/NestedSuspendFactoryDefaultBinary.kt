// ENABLE_SUSPEND_PROVIDERS

// MODULE: lib
@Inject
class Service private constructor(val left: Int, val label: String = left.toString())

// MODULE: main(lib)
@DependencyGraph
interface Graph {
  val service: SuspendProvider<Service>

  @Provides suspend fun left(): Int = 3
}

fun box(): String = runBlocking {
  assertEquals("3", createGraph<Graph>().service().label)
  "OK"
}
