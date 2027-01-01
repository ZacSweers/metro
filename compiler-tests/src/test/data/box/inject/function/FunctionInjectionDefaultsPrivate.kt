// ENABLE_TOP_LEVEL_FUNCTION_INJECTION

private fun getLabel() = "OK"

@Inject
fun label(message: String = getLabel()): String = message

@DependencyGraph
interface Graph {
  val label: Label
}

fun box(): String = createGraph<Graph>().label()
