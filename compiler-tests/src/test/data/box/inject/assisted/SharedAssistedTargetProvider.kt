// CHECK_BYTECODE_TEXT
// FILE: Graph.kt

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

@DependencyGraph(AppScope::class)
interface Graph {
  val first: () -> First
  val second: Second
  val client: Client
}

// FILE: Test.kt

fun box(): String {
  val graph = createGraph<Graph>()
  val first = graph.first().create(1)
  val second = graph.second.create(2)
  assertEquals(1, first.id)
  assertEquals(2, second.id)
  assertSame(graph.client, first.client)
  assertSame(graph.client, second.client)
  return "OK"
}

// The two factories read the shared field in the graph initializer or in the switch.
// 1 PUTFIELD Graph\$Impl.screenFactory
// 2 GETFIELD Graph\$Impl.screenFactory
