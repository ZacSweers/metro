// METRO_JVM_ONLY
// DEFER_JVM_ALLOCATION
// CHECK_BYTECODE_TEXT
// FILE: Graph.kt

val events = mutableListOf<String>()

@Inject class Child {
  companion object {
    init {
      events += "child class"
    }
  }

  init {
    events += "child"
  }
}

@Inject class Parent(val child: Child) {
  companion object {
    init {
      events += "parent class"
    }
  }

  init {
    events += "parent"
  }
}

@DependencyGraph
interface Graph {
  val parent: Parent
}

// FILE: Test.kt
fun box(): String {
  val graph = createGraph<Graph>()
  assertTrue(events.isEmpty())
  graph.parent
  assertEquals(listOf("parent class", "child class", "child", "parent"), events)
  return "OK"
}

// Class initialization still precedes child construction when allocation moves.
// @Graph$Impl.class:
// 1 (?s)INVOKESTATIC Parent\.\$metro.*NEW Child.*NEW Parent
