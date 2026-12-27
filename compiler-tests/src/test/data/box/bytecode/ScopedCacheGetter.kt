// METRO_JVM_ONLY
// ENABLE_SWITCHING_PROVIDERS: false
// CHECK_BYTECODE_TEXT
// FILE: Graph.kt

@Inject @SingleIn(AppScope::class) class Owner
@Inject class Shared(val owner: Owner)
@Inject class Left(val shared: Shared)
@Inject class Right(val shared: Shared)

@DependencyGraph(AppScope::class)
interface Graph {
  val owner: Owner
  val left: Left
  val right: Right
}

// FILE: Test.kt

/** The shared getter and public accessor must both use the finalized cache type. */
fun box(): String {
  val graph = createGraph<Graph>()
  assertNotSame(graph.left.shared, graph.right.shared)
  assertSame(graph.owner, graph.left.shared.owner)
  assertSame(graph.owner, graph.right.shared.owner)
  return "OK"
}

// @Graph$Impl.class:
// 2 INVOKEVIRTUAL dev/zacsweers/metro/internal/DoubleCheck\.invoke
// 0 INVOKEINTERFACE dev/zacsweers/metro/Provider\.invoke
