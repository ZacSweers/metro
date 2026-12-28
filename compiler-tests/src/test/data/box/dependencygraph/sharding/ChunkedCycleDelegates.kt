// METRO_JVM_ONLY
// STATEMENTS_PER_INIT_FUN: 1
// ENABLE_GRAPH_SHARDING: true
// KEYS_PER_GRAPH_SHARD: 2

import dev.zacsweers.metro.internal.SwitchingProvider

@Inject @SingleIn(AppScope::class) class First(val self: () -> First)
@Inject class Second(val self: () -> Second)

@DependencyGraph(AppScope::class)
interface AppGraph {
  val first: First
  val second: Second
}

class Owner(val graph: NestedGraph, val first: First, val child: () -> Child)
@Inject @SingleIn(AppScope::class) class Child(val owner: Owner)

@DependencyGraph(AppScope::class)
interface NestedGraph {
  val first: First
  val owner: Owner

  // The cycle occupies its own shard. Its delegate needs the graph and the first shard.
  @Provides @SingleIn(AppScope::class)
  fun provideOwner(first: First, child: () -> Child): Owner = Owner(this, first, child)
}

fun box(): String {
  val graph = createGraph<AppGraph>()

  // Two field initializers and two delegate calls each need their own helper.
  // Fast init also initializes a shared switching provider.
  val hasDispatcher = graph.javaClass.declaredFields.any { it.type == SwitchingProvider::class.java }
  val expectedHelpers = if (hasDispatcher) { 5 } else { 4 }
  assertEquals(expectedHelpers, graph.javaClass.declaredMethods.count { it.name.startsWith("init") })
  assertSame(graph.first, graph.first.self())
  assertNotSame(graph.second, graph.second.self())

  val nested = createGraph<NestedGraph>()
  assertEquals(2, nested.javaClass.declaredClasses.count { it.simpleName.startsWith("Shard") })
  assertSame(nested, nested.owner.graph)
  assertSame(nested.first, nested.owner.first)
  assertSame(nested.owner, nested.owner.child().owner)
  return "OK"
}
