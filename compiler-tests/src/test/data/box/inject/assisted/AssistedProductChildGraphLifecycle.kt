private val events = mutableListOf<String>()

@GraphExtension
interface Child : CloseableGraph {
  @OnGraphInit fun start() { events += "start" }
  @OnGraphClose fun stop() { events += "stop" }
}

@AssistedInject
class Product(@Assisted val id: Int, val child: Child) {
  @AssistedFactory
  interface Factory {
    fun create(id: Int): Product
  }
}

@DependencyGraph
interface Parent : CloseableGraph {
  val child: Child
  val factory: Product.Factory
}

fun box(): String {
  val parent = createGraph<Parent>()
  val factory = parent.factory
  assertTrue(events.isEmpty())

  val first = factory.create(1)
  assertEquals(listOf("start"), events)
  first.child.close()
  val second = parent.factory.create(2)
  assertNotSame(first.child, second.child)
  assertEquals(listOf("start", "stop", "start"), events)

  parent.close()
  assertEquals(listOf("start", "stop", "start", "stop"), events)
  assertFailsWith<IllegalStateException> { factory.create(3) }
  return "OK"
}
