@Inject
class Box<T> private constructor(val value: T)

@DependencyGraph
interface Graph {
  val text: Box<String>
  val number: Box<Int>
  val textProvider: Provider<Box<String>>
  val numberProvider: Provider<Box<Int>>

  @Provides fun provideText(): String = "Metro"
  @Provides fun provideNumber(): Int = 42
}

fun box(): String {
  val graph = createGraph<Graph>()
  assertEquals("Metro", graph.text.value)
  assertEquals(42, graph.number.value)
  assertEquals(42, graph.numberProvider().value)
  assertEquals("Metro", graph.textProvider().value)
  return "OK"
}
