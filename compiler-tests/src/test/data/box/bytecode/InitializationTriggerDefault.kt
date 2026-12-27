// METRO_JVM_ONLY
// CHECK_BYTECODE_TEXT
// FILE: Owners.kt

@Inject class Child

@Inject class Parent(val child: Child)

// FILE: Graph.kt

@DependencyGraph
interface Graph {
  val parent: Parent
}

// FILE: Test.kt
fun box(): String {
  val graph = createGraph<Graph>()
  assertNotSame(graph.parent.child, graph.parent.child)
  return "OK"
}

// Default graph modules keep ordinary construction and add no method to the owner.
// @Graph$Impl.class:
// 1 (?s)NEW Parent.*NEW Child
// 0 INVOKESTATIC Parent\.\$metro
// @Parent.class:
// 0 \$metro
