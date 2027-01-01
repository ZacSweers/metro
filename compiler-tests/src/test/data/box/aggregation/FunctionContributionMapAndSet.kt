// ENABLE_TOP_LEVEL_FUNCTION_INJECTION
// CONTRIBUTES_AS_INJECT

// A function can contribute to a set and a map or to two differently qualified sets.

@ContributesIntoMap(AppScope::class)
@StringKey("notes")
@ContributesIntoSet(AppScope::class)
fun notes(prefix: String, count: Int): String = prefix + count

@ContributesIntoSet(AppScope::class, binding = binding<@Named("a") CharSequence>())
@ContributesIntoSet(AppScope::class, binding = binding<@Named("b") CharSequence>())
fun greeting(): String = "OK"

@DependencyGraph(AppScope::class)
interface Graph {
  @Named("a") val first: Set<CharSequence>
  @Named("b") val second: Set<CharSequence>
  val messages: Set<String>
  val byName: Map<String, String>

  @Provides val prefix: String get() = "note "
  @Provides val count: Int get() = 7
}

fun box(): String {
  val graph = createGraph<Graph>()
  assertEquals(setOf("note 7"), graph.messages)
  assertEquals(mapOf("notes" to "note 7"), graph.byName)
  assertEquals("OK", graph.first.single())
  assertEquals("OK", graph.second.single())
  return "OK"
}
