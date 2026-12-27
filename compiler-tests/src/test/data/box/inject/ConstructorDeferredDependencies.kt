// METRO_JVM_ONLY
// DEFER_JVM_ALLOCATION

var created = 0

@SingleIn(AppScope::class) @Inject class Shared

@Inject class Item(val shared: Shared) {
  val id = ++created
}

@Inject class Consumer(val lazyItem: Lazy<Item>, val items: Provider<Item>)

@DependencyGraph(AppScope::class)
interface Graph {
  val consumer: Consumer
}

fun box(): String {
  val graph = createGraph<Graph>()
  val first = graph.consumer
  val second = graph.consumer
  assertEquals(0, created)

  // Each lazy caches one item. The provider creates a new item on every call.
  val cached = first.lazyItem.value
  assertSame(cached, first.lazyItem.value)
  assertNotSame(cached, second.lazyItem.value)
  val fresh = first.items()
  assertNotSame(fresh, first.items())
  assertSame(cached.shared, fresh.shared)
  assertEquals(4, created)
  return "OK"
}
