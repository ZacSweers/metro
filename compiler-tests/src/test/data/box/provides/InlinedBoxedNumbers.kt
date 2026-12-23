// METRO_JVM_ONLY
// MODULE: lib
// FILE: Bindings.kt
const val BYTE: Byte = 7
const val SHORT: Short = 300

@BindingContainer
object Bindings {
  @Provides @Named("byte") fun byte(): Number = BYTE
  @Provides @Named("short") fun short(): Number = SHORT
  @Provides @Named("int") fun int(): Number = 3
  @Provides @Named("long") fun long(): Number = 4L
  @Provides @Named("float") fun float(): Number = 5.0f
  @Provides @Named("double") fun double(): Number = 6.0
  @Provides @Named("boolean") fun boolean(): Any = true
  @Provides @Named("char") fun char(): Any = 'Z'
}

// MODULE: main(lib)
// CHECK_BYTECODE_TEXT
// FILE: Graph.kt
@DependencyGraph(bindingContainers = [Bindings::class])
interface Graph {
  @get:Named("byte") val byte: Number
  @get:Named("short") val short: Number
  @get:Named("int") val int: Number
  @get:Named("long") val long: Number
  @get:Named("float") val float: Number
  @get:Named("double") val double: Number
  @get:Named("boolean") val boolean: Any
  @get:Named("char") val char: Any
}

// FILE: Test.kt
fun box(): String {
  val graph = createGraph<Graph>()
  assertEquals(listOf(Byte::class, Short::class), listOf(graph.byte::class, graph.short::class))
  assertEquals(BYTE, graph.byte)
  assertEquals(SHORT, graph.short)
  assertEquals(3, graph.int)
  assertEquals(4L, graph.long)
  assertEquals(5.0f, graph.float)
  assertEquals(6.0, graph.double)
  assertEquals(true, graph.boolean)
  assertEquals('Z', graph.char)
  return "OK"
}

// The graph inlines both constants after decoding the library metadata.
// @Graph$Impl.class:
// 1 BIPUSH 7
// 1 SIPUSH 300
