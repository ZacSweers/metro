// ENABLE_TOP_LEVEL_FUNCTION_INJECTION
// MODULE: lib
// FILE: Greeting.kt

class Token

@Inject
fun greeting(
  first: Token,
  @Assisted prefix: String,
  @Named("second") second: Token = first,
  message: String = prefix + "K",
  suffix: Int? = 1,
): String {
  assertSame(first, second)
  return message + suffix
}

// MODULE: main(lib)
// FILE: Main.kt

@DependencyGraph
interface Graph {
  val greeting: Greeting
  @Provides fun token(): Token = Token()
  @Provides val suffix: Int? get() = null
}

fun box(): String {
  val greeting = createGraph<Graph>().greeting
  assertEquals("OKnull", greeting("O"))
  assertEquals("AKnull", greeting("A"))
  return "OK"
}
