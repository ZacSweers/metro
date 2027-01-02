// MIN_COMPILER_VERSION: 2.3.20
// GENERATE_CONTRIBUTION_HINTS_IN_FIR

// The app can still bind and call Message when only the app generates contribution providers.

// MODULE: lib
// GENERATE_CONTRIBUTION_PROVIDERS: false
// ENABLE_TOP_LEVEL_FUNCTION_INJECTION
// CONTRIBUTES_AS_INJECT
// FILE: Message.kt
@ContributesIntoSet(AppScope::class)
fun message(): String = "OK"

// MODULE: main(lib)
// GENERATE_CONTRIBUTION_PROVIDERS: true
// FILE: Main.kt
@DependencyGraph(AppScope::class)
interface Graph {
  @Binds fun bindMessage(): Message
  val message: Message
  val messages: Set<String>
}

fun box(): String {
  val graph = createGraph<Graph>()
  assertEquals("OK", graph.messages.single())
  return graph.message()
}
