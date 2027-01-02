// ENABLE_TOP_LEVEL_FUNCTION_INJECTION

// With contributesAsInject off, @Inject lets message() contribute to the set.

@Inject
@ContributesIntoSet(AppScope::class)
fun message(): String = "OK"

@DependencyGraph(AppScope::class)
interface Graph {
  val messages: Set<String>
}

fun box(): String = createGraph<Graph>().messages.single()
