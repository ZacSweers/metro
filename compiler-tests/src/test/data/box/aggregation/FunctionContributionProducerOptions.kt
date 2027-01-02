// GENERATE_CONTRIBUTION_PROVIDERS: false
// GENERATE_CONTRIBUTION_HINTS_IN_FIR

// The app finds the annotated overload even when only the library enables function injection.

// MODULE: lib
// ENABLE_TOP_LEVEL_FUNCTION_INJECTION
// CONTRIBUTES_AS_INJECT
// FILE: Messages.kt
abstract class OtherScope

@ContributesIntoSet(AppScope::class)
@ContributesIntoSet(OtherScope::class)
fun message(number: Int): String = "message $number"

fun message(text: String): String = text

// MODULE: main(lib)
// FILE: Main.kt
@DependencyGraph(AppScope::class)
interface MessageGraph {
  val message: Message
  val messages: Set<String>

  @Provides val number: Int get() = 42
}

fun box(): String {
  val graph = createGraph<MessageGraph>()
  assertEquals("message 42", graph.message())
  assertEquals(setOf("message 42"), graph.messages)
  return "OK"
}
