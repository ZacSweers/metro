@Inject class Reader<T>(val read: () -> T)

@DependencyGraph
interface AppGraph {
  val text: Reader<String?>
  val number: Reader<Int>

  @Provides fun provideText(): String? = null
  @Provides fun provideNumber(): Int = 42
}

fun box(): String {
  val graph = createGraph<AppGraph>()
  assertNull(graph.text.read())
  assertEquals(42, graph.number.read())
  return "OK"
}
