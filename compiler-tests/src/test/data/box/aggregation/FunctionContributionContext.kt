// ENABLE_TOP_LEVEL_FUNCTION_INJECTION
// CONTRIBUTES_AS_INJECT
// LANGUAGE: +ContextParameters

// Metro injects a named context and tells two unnamed lists apart by element type.

class Prefix(val value: String)

context(prefix: Prefix)
@ContributesIntoSet(AppScope::class)
fun greeting(value: String): String = prefix.value + value

context(_: List<String>, _: List<Int>)
@ContributesIntoSet(AppScope::class)
fun unnamedGreeting(): String = contextOf<List<String>>().single() + contextOf<List<Int>>().single()

@DependencyGraph(AppScope::class)
interface Graph {
  val greetings: Set<String>

  @Provides val strings: List<String> get() = listOf("value")
  @Provides val ints: List<Int> get() = listOf(1)
  @Provides val prefix: Prefix get() = Prefix("O")
  @Provides val value: String get() = "K"
}

fun box(): String {
  assertEquals(setOf("OK", "value1"), createGraph<Graph>().greetings)
  return "OK"
}
