// ENABLE_TOP_LEVEL_FUNCTION_INJECTION

// The wrapper must be able to call a file-private function even without default arguments.

@Inject
private fun message(text: String): String = text

@DependencyGraph
interface Graph {
  val message: Message

  @Provides val text: String get() = "OK"
}

fun box(): String = createGraph<Graph>().message()
