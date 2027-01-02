// ENABLE_TOP_LEVEL_FUNCTION_INJECTION
// CONTRIBUTES_AS_INJECT

// The default message can call a private helper with the injected prefix.

private fun label(prefix: String) = prefix + "K"

@ContributesIntoSet(AppScope::class)
fun welcome(@Named("prefix") prefix: String, message: String = label(prefix)): String = message

@DependencyGraph(AppScope::class)
interface Graph {
  @Named("prefix") @Provides val prefix: String get() = "O"
  val all: Set<String>
}

fun box(): String = createGraph<Graph>().all.single()
