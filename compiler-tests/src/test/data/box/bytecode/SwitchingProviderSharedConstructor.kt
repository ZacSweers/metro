// ENABLE_SWITCHING_PROVIDERS: true
// CHECK_BYTECODE_TEXT
// FILE: Graph.kt

var created = 0

@Inject class Leaf {
  init {
    created++
  }
}

@Inject class Shared(val leaf: Leaf)
@Inject class Left(val shared: Shared)
@Inject class Right(val shared: Shared)
@Inject class Root(val left: Left, val right: Right, val leaf: Provider<Leaf>)

@DependencyGraph
interface AppGraph {
  val root: Provider<Root>
  val shared: Shared
}

// FILE: Test.kt

fun box(): String {
  created = 0
  val graph = createGraph<AppGraph>()
  val provider = graph.root
  assertEquals(0, created)

  val first = provider()
  val second = provider()
  assertEquals(4, created)
  assertNotSame(first.left.shared, first.right.shared)
  assertNotSame(first.left.shared, second.left.shared)
  assertNotSame(first.left.shared, graph.shared)
  assertSame(first.leaf, second.leaf)
  assertNotSame(first.left.shared.leaf, first.leaf())
  assertEquals(6, created)

  return "OK"
}

// Only Root and Leaf need providers. All three reads of Shared use the same getter.
// @AppGraph$Impl.class:
// 2 final Ldev/zacsweers/metro/Provider;
// 1 NEW Shared
