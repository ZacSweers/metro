// METRO_JVM_ONLY
// MODULE: lib
// FILE: Bindings.kt
const val CODE: UInt = 7u
const val BYTE_CODE: UByte = 9u
const val SHORT_CODE: UShort = 330u
const val LONG_CODE: ULong = 415uL

@BindingContainer
object UnsignedBindings {
  @Provides fun code(): UInt = CODE
  @Provides fun byteCode(): UByte = BYTE_CODE
  @Provides fun shortCode(): UShort = SHORT_CODE
  @Provides fun longCode(): ULong = LONG_CODE
  @Provides fun boxedCode(): Any = CODE
}

// MODULE: main(lib)
// FILE: Graph.kt
@DependencyGraph(bindingContainers = [UnsignedBindings::class])
interface UnsignedGraph {
  val code: UInt
  val byteCode: UByte
  val shortCode: UShort
  val longCode: ULong
  val boxedCode: Any
}

fun box(): String {
  val graph = createGraph<UnsignedGraph>()
  assertEquals(CODE, graph.code)
  assertEquals(BYTE_CODE, graph.byteCode)
  assertEquals(SHORT_CODE, graph.shortCode)
  assertEquals(LONG_CODE, graph.longCode)
  assertEquals(CODE, graph.boxedCode)
  return "OK"
}
