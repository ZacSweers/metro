// ENABLE_GRAPH_SHARDING: true
// KEYS_PER_GRAPH_SHARD: 1
// MULTIBINDING_CHUNK_SIZE: 2

@DependencyGraph
interface Parent {
  val child: Child
  val entries: Map<Int, () -> String>

  @Provides @IntoMap @IntKey(1) fun first(): String = "parent"
  @Provides @IntoMap @IntKey(2) fun second(): String = "second"
  @Provides @IntoMap @IntKey(3) fun third(): String = "third"
}

@GraphExtension
interface Child {
  val entries: Map<Int, () -> String>
  val grandchild: Grandchild

  @Provides @IntoMap @IntKey(4) fun fourth(): String = "child"
}

@GraphExtension
interface Grandchild {
  val entries: Map<Int, () -> String>

  @Provides @IntoMap @IntKey(5) fun fifth(): String = "grandchild"
}

fun box(): String {
  val parent = createGraph<Parent>()
  val child = parent.child
  val grandchild = child.grandchild
  assertEquals("parent", grandchild.entries.getValue(1)())
  assertEquals("child", grandchild.entries.getValue(4)())
  assertEquals("grandchild", grandchild.entries.getValue(5)())
  return "OK"
}
