var creations = 0

@Inject
class A {
  init {
    creations++
  }
}

class Box(val a: A)

@Inject
@SingleIn(AppScope::class)
class Client(val a: A, val box: Box = Box(a))

// The factory shares one provider for both parameters. Each argument still needs a fresh A.
@Inject
class PairClient(val first: A, val second: A, val box: Box = Box(first))

@DependencyGraph(AppScope::class)
interface AppGraph {
  val client: Client
  val pairs: Provider<PairClient>
}

@DependencyGraph(AppScope::class)
interface OverrideGraph {
  val client: Client

  @DependencyGraph.Factory
  fun interface Factory {
    fun create(@Provides box: Box): OverrideGraph
  }
}

fun box(): String {
  val graph = createGraph<AppGraph>()
  val pairs = graph.pairs
  assertEquals(0, creations)

  val client = graph.client
  assertEquals(1, creations)
  assertSame(client.a, client.box.a)
  assertSame(client, graph.client)
  assertEquals(1, creations)

  val first = pairs()
  assertEquals(3, creations)
  assertNotSame(first.first, first.second)
  assertSame(first.first, first.box.a)
  val next = pairs()
  assertEquals(5, creations)
  assertNotSame(first.first, next.first)
  assertSame(next.first, next.box.a)

  val override = createGraphFactory<OverrideGraph.Factory>().create(client.box).client
  assertSame(client.box, override.box)
  assertNotSame(client.a, override.a)
  assertEquals(6, creations)

  val fresh = createGraph<AppGraph>().client
  assertNotSame(client.a, fresh.a)
  assertSame(fresh.a, fresh.box.a)
  assertEquals(7, creations)
  return "OK"
}
