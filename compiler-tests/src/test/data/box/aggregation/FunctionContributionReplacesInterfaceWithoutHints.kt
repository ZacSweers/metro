// GENERATE_CONTRIBUTION_HINTS: false
// ENABLE_TOP_LEVEL_FUNCTION_INJECTION
// CONTRIBUTES_AS_INJECT

// Replacing Defaults removes its legacy set entry even with contribution hints off.

@ContributesTo(AppScope::class)
interface Defaults {
  @Provides @IntoSet fun legacy(): String = "legacy"
}

@ContributesIntoSet(AppScope::class, replaces = [Defaults::class])
fun replacement(): String = "OK"

@DependencyGraph(AppScope::class)
interface Graph {
  val entries: Set<String>
}

fun box(): String = createGraph<Graph>().entries.single()
