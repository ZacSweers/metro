// ENABLE_TOP_LEVEL_FUNCTION_INJECTION
// CHECK_BYTECODE_TEXT

// Graphs call visible constructors directly and use the factory for the others.

// MODULE: lib
// FILE: Messages.kt
@Inject
fun Message(number: Int): Int = number

@Inject
internal fun Label(number: Int): String = number.toString()

// The default argument keeps the wrapper in the same file as this private function.
@Inject
private fun IsEven(number: Int = 0): Boolean = number % 2 == 0

// FILE: Local.kt
@DependencyGraph
interface LocalGraph {
  val label: Label
  val isEven: IsEven

  @Provides val number: Int get() = 7
}

// @LocalGraph$Impl.class:
// 1 INVOKESPECIAL Label\.<init>
// 1 INVOKE.*IsEven\$MetroFactory.*\.newInstance

// MODULE: main(lib)
// FILE: Main.kt
@DependencyGraph
abstract class MessageGraph {
  abstract val message: Message
  abstract val label: Label

  var calls = 0

  @Provides private fun number(): Int = calls++
}

// FILE: Test.kt
fun box(): String {
  val local = createGraph<LocalGraph>()
  assertEquals("7", local.label())
  assertFalse(local.isEven())

  val graph = createGraph<MessageGraph>()
  val message = graph.message
  assertEquals(0, graph.calls)
  assertEquals(0, message())
  assertEquals(1, message())
  assertEquals("2", graph.label())
  return "OK"
}

// @MessageGraph$Impl.class:
// 1 INVOKESPECIAL Message\.<init>
// 1 INVOKE.*Label\$MetroFactory.*\.newInstance
