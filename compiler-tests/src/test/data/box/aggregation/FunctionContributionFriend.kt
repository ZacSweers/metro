// ENABLE_TOP_LEVEL_FUNCTION_INJECTION
// CONTRIBUTES_AS_INJECT
// GENERATE_CONTRIBUTION_PROVIDERS: false
// GENERATE_CONTRIBUTION_HINTS_IN_FIR

// A friend module can see internal set and map entries without generated providers.

// MODULE: lib
@ContributesIntoSet(AppScope::class)
internal fun greeting(): String = "hello"

@StringKey("lib")
@ContributesIntoMap(AppScope::class)
internal fun libraryValue(): String = "value"

// MODULE: main()(lib)
@DependencyGraph(AppScope::class)
internal interface Graph {
  val messages: Set<String>
  val values: Map<String, String>
}

fun box(): String {
  val graph = createGraph<Graph>()
  assertEquals(setOf("hello"), graph.messages)
  assertEquals(mapOf("lib" to "value"), graph.values)
  return "OK"
}
