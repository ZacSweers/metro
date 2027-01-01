// ENABLE_TOP_LEVEL_FUNCTION_INJECTION
// OPTIONAL_DEPENDENCY_BEHAVIOR: REQUIRE_OPTIONAL_BINDING

@Inject
fun <T : Any> select(
  @Assisted fallback: T,
  @OptionalBinding value: Lazy<T> = lazy { fallback },
): Lazy<T> = value

@DependencyGraph
interface Graph {
  val select: Select<String>
}

fun box(): String {
  val select = createGraph<Graph>().select
  val first = select("O")
  val second = select("K")
  assertFalse(first.isInitialized())
  assertFalse(second.isInitialized())
  return first.value + second.value
}
