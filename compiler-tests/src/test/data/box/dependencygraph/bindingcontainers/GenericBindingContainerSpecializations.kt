// Both specializations include the same transitive binding.
@BindingContainer
object Shared {
  @Provides fun flag(): Boolean = true
}

@BindingContainer(includes = [Shared::class])
class Module<T : Any>(private val value: T) {
  var calls = 0

  @Provides fun provideValue(): T {
    calls++
    return value
  }
}

interface Values {
  val text: String
  val number: Int
  val flag: Boolean
}

@DependencyGraph
interface StringFirst : Values {
  @DependencyGraph.Factory
  interface Factory {
    fun create(@Includes strings: Module<String>, @Includes ints: Module<Int>): StringFirst
  }
}

@DependencyGraph
interface IntFirst : Values {
  @DependencyGraph.Factory
  interface Factory {
    fun create(@Includes ints: Module<Int>, @Includes strings: Module<String>): IntFirst
  }
}

fun box(): String {
  val strings = Module("one")
  val ints = Module(2)
  val stringFirst = createGraphFactory<StringFirst.Factory>().create(strings, ints)
  val intFirst = createGraphFactory<IntFirst.Factory>().create(ints, strings)

  for (graph in listOf(stringFirst, intFirst)) {
    assertEquals("one", graph.text)
    assertEquals(2, graph.number)
    assertTrue(graph.flag)
  }

  assertEquals(2, strings.calls)
  assertEquals(2, ints.calls)
  return "OK"
}
