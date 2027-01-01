// ENABLE_TOP_LEVEL_FUNCTION_INJECTION
// ENABLE_SUSPEND_PROVIDERS
// WITH_COROUTINES

@Inject
suspend fun welcome(message: String = "OK"): String = message

@DependencyGraph
interface Graph {
  val welcome: Welcome
}

fun box(): String = runBlocking { createGraph<Graph>().welcome() }
