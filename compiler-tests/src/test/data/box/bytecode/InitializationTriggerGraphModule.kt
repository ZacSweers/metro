// METRO_JVM_ONLY
// MODULE: lib
// FILE: Library.kt

val events = StringBuilder()

@Inject class Leaf {
  init {
    events.append('L')
  }
}

@Inject class External(val leaf: Leaf) {
  companion object {
    init {
      events.append('E')
    }
  }
}

// MODULE: main(lib)
// DEFER_JVM_ALLOCATION
// CHECK_BYTECODE_TEXT
// FILE: Owner.kt

@Inject class Local(val external: External) {
  companion object {
    init {
      events.append('P')
    }
  }
}

// FILE: Graph.kt

@DependencyGraph
interface Graph {
  val local: Local
}

// FILE: Test.kt
fun box(): String {
  val graph = createGraph<Graph>()
  assertEquals("", events.toString())
  assertNotSame(graph.local.external, graph.local.external)
  assertEquals("PELL", events.toString())
  return "OK"
}

// Only the graph module opted in. A library replacement needs just its original constructor.
// @Graph$Impl.class:
// 1 (?s)INVOKESTATIC Local\.\$metro.*NEW External.*NEW Leaf.*NEW Local
// 0 INVOKESTATIC External\.\$metro
