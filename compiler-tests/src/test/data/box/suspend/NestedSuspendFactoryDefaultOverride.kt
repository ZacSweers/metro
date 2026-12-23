// ENABLE_SUSPEND_PROVIDERS

@Inject
class Service(val left: Int, val label: String = error("Expected a binding"))

@DependencyGraph
interface Graph {
  val service: SuspendProvider<Service>

  @Provides suspend fun left(): Int = 3

  @Provides fun label(): String = "OK"
}

fun box(): String = runBlocking { createGraph<Graph>().service().label }
