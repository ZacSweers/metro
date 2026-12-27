// MODULE: lib
@SingleIn(AppScope::class) @Inject class Client

@AssistedInject class Screen(@Assisted val id: Int, val client: Client)

@AssistedFactory
interface First {
  fun create(id: Int): Screen
}

@AssistedFactory
interface Second {
  fun create(id: Int): Screen
}

// MODULE: main(lib)
@DependencyGraph(AppScope::class)
interface Graph {
  val first: First
  val firstProvider: Provider<First>
  val secondProvider: Provider<Second>
  val second: Second
  val client: Client
}

fun box(): String {
  val graph = createGraph<Graph>()
  val first = graph.first
  val second = graph.secondProvider()
  assertSame(graph.firstProvider, graph.firstProvider)
  assertSame(graph.secondProvider, graph.secondProvider)
  assertSame(first, graph.firstProvider())
  assertSame(second, graph.second)
  assertSame(second, graph.secondProvider())
  assertNotSame<Any>(first, second)

  val a = first.create(1)
  val b = second.create(2)
  assertEquals(1, a.id)
  assertEquals(2, b.id)
  assertSame(graph.client, a.client)
  assertSame(graph.client, b.client)
  return "OK"
}
