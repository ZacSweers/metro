// LANGUAGE: +ContextParameters
// ENABLE_TOP_LEVEL_FUNCTION_INJECTION

context(_: List<String>, @Assisted suffix: String, _: List<Int>)
@Inject
fun describe(@Assisted prefix: String, number: Long): String =
  prefix + contextOf<List<String>>().single() + contextOf<List<Int>>().single() + number + suffix

@DependencyGraph
interface Graph {
  val describe: Describe

  @Provides val strings: List<String> get() = listOf("value")
  @Provides val ints: List<Int> get() = listOf(1)
  @Provides val number: Long get() = 2L
}

fun box(): String {
  val describe = createGraph<Graph>().describe
  assertEquals("[value12]", with("]") { describe("[") })
  return "OK"
}
