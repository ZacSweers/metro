// METRO_JVM_ONLY
// MODULE: lib
// FILE: Library.kt

interface BinaryService

abstract class LibraryBase {
  companion object {
    @JvmStatic
    @JvmName("\$metro")
    fun existingMethod() {}
  }
}

// MODULE: main(lib)
// DEFER_JVM_ALLOCATION
// CHECK_BYTECODE_TEXT
// FILE: Owners.kt

val events = StringBuilder()

open class Ancestor {
  companion object {
    @JvmStatic fun `$metro`() {
      events.append('U')
    }
  }
}

abstract class Middle : Ancestor()

@Inject class Leaf {
  init {
    events.append('L')
  }
}

@Inject class Parent(val leaf: Leaf) : Middle() {
  companion object {
    init {
      events.append('P')
    }
  }
}

@Inject class LibraryChild(val leaf: Leaf) : LibraryBase()

@Inject class BinaryChild(val leaf: Leaf) : BinaryService

interface Service

abstract class Base : Service

@Inject class Local(val leaf: Leaf) : Base()

// FILE: Graph.kt

@DependencyGraph
interface Graph {
  val parent: Parent
  val libraryChild: LibraryChild
  val local: Local
}

// FILE: Test.kt
fun box(): String {
  // An existing Java caller can name Parent when it invokes the inherited bridge.
  Parent::class.java.getMethod("\$metro").invoke(null)
  assertEquals("U", events.toString())
  assertEquals(LibraryBase::class.java, LibraryChild::class.java.getMethod("\$metro").declaringClass)

  val graph = createGraph<Graph>()
  val first = graph.parent.leaf
  assertEquals("UPL", events.toString())
  assertNotSame(first, graph.local.leaf)
  return "OK"
}

// @Graph$Impl.class:
// 1 (?s)NEW Parent.*NEW Leaf
// 0 INVOKESTATIC Parent\.\$metro
// 0 INVOKESTATIC LibraryChild\.\$metro
// 1 (?s)INVOKESTATIC Local\.\$metro.*NEW Leaf.*NEW Local
// @Parent.class:
// 0 \$metro
// @LibraryChild.class:
// 0 \$metro
// @BinaryChild.class:
// 0 \$metro
// @Local.class:
// 1 \$metro
