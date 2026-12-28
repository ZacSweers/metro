// METRO_JVM_ONLY
// FUNCTION_CHUNKING_FACTOR: 0.05
// MAX_INLINE_BINDING_SIZE: 120

import java.lang.reflect.Modifier

private var created = 0

@Inject class Leaf {
  val index = ++created
}

@Inject class Left(val leaf: Leaf, val cached: Cached)
@Inject class Right(val leaf: Leaf, val cached: Cached)
@Inject class Shared(val left: Left, val right: Right)
@Inject @SingleIn(AppScope::class) class Cached
@Inject class Consumer(val first: Shared, val second: Shared, val a: Cached, val b: Cached)
@Inject class Root(val consumer: Consumer)
@Inject class Entry(val root: Root)

@DependencyGraph(AppScope::class)
interface Graph {
  val entry: Entry
}

fun box(): String {
  val graph = createGraph<Graph>()
  val getters = graph.javaClass.declaredMethods
    .filter { Modifier.isPrivate(it.modifiers) && it.parameterCount == 0 }
    .map { it.returnType }

  // Shared costs seven calls. Splitting either branch alone would fit the limit.
  assertContains(getters, Shared::class.java)
  assertContains(getters, Left::class.java)
  assertContains(getters, Right::class.java)
  assertFalse(Consumer::class.java in getters)

  // Extracting Root brings Entry below the scaled depth limit of three.
  assertContains(getters, Root::class.java)
  assertFalse(Entry::class.java in getters)
  assertEquals(0, created)

  with(graph.entry.root.consumer) {
    assertEquals(listOf(1, 2), listOf(first.left.leaf.index, first.right.leaf.index))
    assertEquals(listOf(3, 4), listOf(second.left.leaf.index, second.right.leaf.index))
    assertSame(a, b)
    assertSame(a, first.left.cached)
    assertSame(a, second.right.cached)
  }
  return "OK"
}
