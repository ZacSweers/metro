// METRO_JVM_ONLY
// DEFER_JVM_ALLOCATION
// MODULE: lib
// FILE: Library.kt

val events = StringBuilder()

@Inject class Leaf {
  init {
    events.append('L')
  }
}

@Inject class LibraryParent(val leaf: Leaf) {
  private companion object {
    init {
      events.append('P')
    }
  }
}

// MODULE: main(lib)
// CHECK_BYTECODE_TEXT
// FILE: Owner.kt

@Inject class Local(val parent: LibraryParent)

@Inject class Unused(val parent: LibraryParent)

@Inject class NeedsMembers(val parent: LibraryParent) {
  @Inject lateinit var value: Leaf
}

@Inject class NoArgs

@Inject class Serialized(val parent: LibraryParent) : java.io.Serializable

@Inject class Collision(val parent: LibraryParent) {
  companion object {
    @JvmField val `$metro` = 1
  }
}

@Inject class Renamed(val parent: LibraryParent) {
  companion object {
    @JvmStatic
    @JvmName("\$metro")
    fun existingMethod() {
      error("A user method cannot act as a trigger")
    }
  }
}

// FILE: Graph.kt

@DependencyGraph
interface Graph {
  val local: Local
  val collision: Collision
  val serialized: Serialized
  val renamed: Renamed
}

@DependencyGraph
interface SecondGraph {
  val local: Local
}

// FILE: Test.kt
fun box(): String {
  val first = createGraph<Graph>().local
  assertEquals("PL", events.toString())
  assertNotSame(first.parent, createGraph<SecondGraph>().local.parent)
  createGraph<Graph>().renamed
  assertEquals("PLLL", events.toString())
  return "OK"
}

// Only the source constructor can supply a method symbol, even if the library also has one.
// @Graph$Impl.class:
// 1 (?s)INVOKESTATIC Local\.\$metro.*getLibraryParent.*NEW Local
// 1 (?s)NEW LibraryParent.*NEW Leaf
// 0 INVOKESTATIC LibraryParent\.\$metro
// 0 INVOKESTATIC Collision\.\$metro
// 0 INVOKESTATIC Serialized\.\$metro
// 0 INVOKESTATIC Renamed\.\$metro
// @SecondGraph$Impl.class:
// 1 (?s)INVOKESTATIC Local\.\$metro.*NEW LibraryParent.*NEW Leaf.*NEW Local
// @Local.class:
// 1 \$metro
// @Unused.class:
// 1 \$metro
// @NoArgs.class:
// 0 \$metro
// @Serialized.class:
// 0 \$metro
// @NeedsMembers.class:
// 0 \$metro
