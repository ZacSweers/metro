var clientsCreated = 0

@Inject class Client {
  init {
    clientsCreated++
  }
}

@AssistedInject
class Screen(@Assisted val id: Int, val client: Client) {
  @AssistedFactory
  interface Factory {
    fun create(id: Int): Screen
  }
}

@DependencyGraph
interface Graph {
  val factory: Screen.Factory
}

fun box(): String {
  clientsCreated = 0
  val graph = createGraph<Graph>()
  val factory = graph.factory
  assertSame(factory, graph.factory)
  assertNotSame(factory, createGraph<Graph>().factory)
  assertEquals(0, clientsCreated)

  val first = factory.create(1)
  val second = factory.create(1)
  assertNotSame(first, second)
  assertNotSame(first.client, second.client)
  assertEquals(1, first.id)
  assertEquals(2, factory.create(2).id)
  assertEquals(3, clientsCreated)
  return "OK"
}
