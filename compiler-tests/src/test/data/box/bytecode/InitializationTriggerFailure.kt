// METRO_JVM_ONLY
// DEFER_JVM_ALLOCATION
// CHECK_BYTECODE_TEXT
// FILE: Graph.kt

val events = StringBuilder()

@Inject class Child {
  init {
    events.append('C')
  }
}

open class Base {
  private companion object {
    init {
      events.append('B')
    }
  }
}

@Inject class Broken(val child: Child) : Base() {
  private companion object {
    init {
      events.append('P')
      error("failed")
    }
  }
}

@DependencyGraph
interface Graph {
  val broken: Broken
}

// FILE: Test.kt
fun box(): String {
  val graph = createGraph<Graph>()
  val first = assertFailsWith<ExceptionInInitializerError> { graph.broken }
  assertEquals("failed", first.cause?.message)
  assertFailsWith<NoClassDefFoundError> { graph.broken }
  assertEquals("BP", events.toString())
  return "OK"
}

// @Graph$Impl.class:
// 1 (?s)INVOKESTATIC Broken\.\$metro.*NEW Child.*NEW Broken
