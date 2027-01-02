// ENABLE_TOP_LEVEL_FUNCTION_INJECTION
// CONTRIBUTES_AS_INJECT

// Replacing the Defaults interface also removes its legacy set entry.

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
