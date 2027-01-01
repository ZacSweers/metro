// ENABLE_TOP_LEVEL_FUNCTION_INJECTION
// CONTRIBUTES_AS_INJECT

// A replacement can change the map key or take the original function's place in a set.

@ContributesIntoSet(AppScope::class)
fun original(): String = "original"

@ContributesIntoSet(AppScope::class, replaces = [Original::class])
fun replacement(): String = "replacement"

@ContributesIntoMap(AppScope::class)
@StringKey("original")
fun originalValue(): String = "original"

@ContributesIntoMap(AppScope::class, replaces = [OriginalValue::class])
@StringKey("new")
fun newValue(): String = "OK"

@DependencyGraph(AppScope::class)
interface Graph {
  val values: Map<String, String>
  val entries: Set<String>
}

@DependencyGraph(AppScope::class, excludes = [Replacement::class])
interface OriginalGraph {
  val entries: Set<String>
}

fun box(): String {
  val graph = createGraph<Graph>()
  assertEquals(setOf("replacement"), graph.entries)
  assertEquals(mapOf("new" to "OK"), graph.values)
  assertEquals(setOf("original"), createGraph<OriginalGraph>().entries)
  return "OK"
}
