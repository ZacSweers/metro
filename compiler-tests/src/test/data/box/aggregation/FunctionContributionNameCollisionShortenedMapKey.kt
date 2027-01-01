// ENABLE_TOP_LEVEL_FUNCTION_INJECTION
// CONTRIBUTES_AS_INJECT
// MAX_GENERATED_CLASS_NAME_LENGTH: 96

// Shortened provider names must still distinguish keys with the same hash.

@ContributesIntoMap(AppScope::class, binding<@StringKey("Aa") String>())
@ContributesIntoMap(AppScope::class, binding<@StringKey("BB") String>())
fun messageWithALongNameThatForcesShortening(): String = "OK"

@DependencyGraph(AppScope::class)
interface Graph {
  val messages: Map<String, String>
}

fun box(): String {
  assertEquals(mapOf("Aa" to "OK", "BB" to "OK"), createGraph<Graph>().messages)
  return "OK"
}
