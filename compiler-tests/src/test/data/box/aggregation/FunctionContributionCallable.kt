// ENABLE_TOP_LEVEL_FUNCTION_INJECTION
// CONTRIBUTES_AS_INJECT
// GENERATE_CONTRIBUTION_PROVIDERS: false

// Calling the wrappers and reading the set use the same injected and default arguments.

@ContributesIntoSet(AppScope::class)
fun label(@Named("required") value: String): String = "value=$value"

@ContributesIntoSet(AppScope::class)
fun welcome(message: String = "OK"): String = message

@DependencyGraph(AppScope::class)
interface LabelGraph {
  val label: Label
  val welcome: Welcome
  val labels: Set<String>

  @Provides @Named("required") val value: String get() = "injected"
}

fun box(): String {
  val graph = createGraph<LabelGraph>()
  assertEquals("value=injected", graph.label())
  assertEquals(setOf("value=injected", "OK"), graph.labels)
  return graph.welcome()
}
