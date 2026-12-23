// ENABLE_SUSPEND_PROVIDERS

@Inject
class Service(val left: Int, val label: String = left.toString(), val right: Long)

@DependencyGraph
interface Graph {
  val service: SuspendProvider<Service>

  @Provides suspend fun left(): Int = 3

  @Provides fun right(): Long = 12L
}

fun box(): String = runBlocking {
  val service = createGraph<Graph>().service()
  assertEquals(3, service.left)
  assertEquals("3", service.label)
  assertEquals(12L, service.right)
  "OK"
}
