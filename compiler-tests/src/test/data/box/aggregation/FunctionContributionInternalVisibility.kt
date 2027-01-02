// ENABLE_TOP_LEVEL_FUNCTION_INJECTION
// CONTRIBUTES_AS_INJECT
// GENERATE_CONTRIBUTION_PROVIDERS: false

// Without generated providers, the app sees only the public set and map entries.

// MODULE: messages
// GENERATE_CONTRIBUTION_HINTS_IN_FIR
// FILE: Messages.kt
@ContributesIntoSet(AppScope::class)
internal fun hidden(): String = "hidden"

@ContributesIntoSet(AppScope::class)
fun visible(): String = "visible"

// MODULE: values
// FILE: Values.kt
@StringKey("hidden")
@ContributesIntoMap(AppScope::class)
internal fun libraryValue(): String = "hidden"

@StringKey("visible")
@ContributesIntoMap(AppScope::class)
fun publicValue(): String = "OK"

// MODULE: main(messages, values)
// FILE: Consumer.kt
@DependencyGraph(AppScope::class)
interface Consumer {
  val entries: Set<String>
  val values: Map<String, String>
}

fun box(): String {
  val graph = createGraph<Consumer>()
  assertEquals(setOf("visible"), graph.entries)
  assertEquals(mapOf("visible" to "OK"), graph.values)
  return "OK"
}
