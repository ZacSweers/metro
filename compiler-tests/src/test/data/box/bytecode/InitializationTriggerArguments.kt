// METRO_JVM_ONLY
// DEFER_JVM_ALLOCATION
// CHECK_BYTECODE_TEXT
// FILE: Graph.kt

val events = StringBuilder()
val failure = IllegalStateException("middle")
var fail = true

@Inject class First {
  init {
    events.append('1')
  }
}

@Inject class Branch(val first: First)

@Inject class Middle {
  init {
    events.append('2')
    if (fail) {
      throw failure
    }
  }
}

@Inject class Last {
  init {
    events.append('3')
  }
}

open class Base(val branch: Branch)

@Inject class Root(branch: Branch, val middle: Middle, val last: Last) : Base(branch) {
  companion object {
    init {
      events.append('P')
    }
  }
}

@DependencyGraph
interface Graph {
  val root: Root
}

// FILE: Test.kt
fun box(): String {
  val graph = createGraph<Graph>()
  // The parent initializes first. A throwing dependency prevents the last argument from running.
  assertSame(failure, assertFailsWith<IllegalStateException> { graph.root })
  assertEquals("P12", events.toString())

  fail = false
  val root = graph.root
  assertEquals("P12123", events.toString())
  assertNotSame(root.branch.first, graph.root.branch.first)
  assertEquals("P12123123", events.toString())
  return "OK"
}

// Both the nested call and the root allocate after their arguments.
// @Graph$Impl.class:
// 1 (?s)INVOKESTATIC Root\.\$metro.*NEW First.*NEW Branch.*NEW Middle.*NEW Last.*NEW Root
