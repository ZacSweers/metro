// STATEMENTS_PER_INIT_FUN: 1

// Two scoped providers force two init helpers on the generic graph.
@DependencyGraph(AppScope::class)
interface GenericGraph<T> {
  val values: List<T>
  val size: Int

  @Provides @SingleIn(AppScope::class) fun values(): List<T> = mutableListOf()
  @Provides @SingleIn(AppScope::class) fun size(values: List<T>): Int = values.size
}

fun box(): String {
  val graph = createGraph<GenericGraph<String>>()
  assertEquals(0, graph.size)
  assertSame(graph.values, graph.values)
  return "OK"
}
