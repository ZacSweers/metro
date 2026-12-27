// METRO_JVM_ONLY
// DEFER_JVM_ALLOCATION
// ENABLE_CIRCUIT
// MODULE: lib
// FILE: Library.kt

val events = StringBuilder()

@Inject class Library {
  private companion object {
    init {
      events.append('L')
    }
  }
}

class ControlLibrary {
  private companion object {
    init {
      events.append('B')
    }
  }
}

// MODULE: main(lib)
// CHECK_BYTECODE_TEXT
// FILE: Graph.kt

@Inject class Child {
  init {
    events.append('C')
  }
}

class Control(val child: Child, val library: ControlLibrary)

@Inject class Parent(val child: Child, val library: Library)

@DependencyGraph
interface Graph {
  val parent: Parent
}

// FILE: Test.kt
fun box(): String {
  // Compose can initialize the library when it reads the stability field of the parent.
  Control(Child(), ControlLibrary())
  createGraph<Graph>().parent
  assertEquals("BCLC", events.toString())
  return "OK"
}

// The parent must initialize before either argument, even when Compose adds its initializer.
// @Graph$Impl.class:
// 1 (?s)INVOKESTATIC Parent\.\$metro.*NEW Child.*NEW Library.*NEW Parent
// @Parent.class:
// 1 GETSTATIC Library\.\$stable
