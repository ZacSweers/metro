// ENABLE_DAGGER_INTEROP
// ENABLE_GRAPH_SHARDING: true
// KEYS_PER_GRAPH_SHARD: 1

abstract class ChildScope private constructor()

@Inject class Item
@SingleIn(ChildScope::class) @Inject class Other

@DependencyGraph(AppScope::class)
interface AppGraph {
  val item: Provider<Item>
  val child: ChildGraph
}

@GraphExtension(ChildScope::class)
interface ChildGraph {
  val item: javax.inject.Provider<Item>
  val other: Other
}

fun box(): String {
  val app = createGraph<AppGraph>()
  val child = app.child
  assertNotSame(app.item(), child.item.get())
  assertNotSame(child.item.get(), child.item.get())
  assertSame(child.item, child.item)
  assertSame(child.other, child.other)
  return "OK"
}
