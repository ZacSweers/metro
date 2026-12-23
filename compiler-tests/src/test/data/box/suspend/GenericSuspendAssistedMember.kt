// ENABLE_SUSPEND_PROVIDERS

class Input
class Config<T>(val value: T)

@HasMemberInjections
abstract class Parent<P> {
  @Inject lateinit var inherited: Config<P>
}

@AssistedInject
class Output<T>(val input: Input, @Assisted val id: Int) : Parent<T>() {
  @Inject lateinit var config: Config<T>

  @AssistedFactory
  interface Factory<T> {
    suspend fun create(id: Int): Output<T>
  }
}

@DependencyGraph
interface Graph {
  val strings: Output.Factory<String>
  val numbers: Output.Factory<Int>

  @Provides suspend fun input(): Input = Input()
  @Provides fun text(): Config<String> = Config("value")
  @Provides fun number(): Config<Int> = Config(42)
}

fun box(): String = runBlocking {
  val graph = createGraph<Graph>()
  val text = graph.strings.create(1)
  val number = graph.numbers.create(2)
  assertEquals("value", text.config.value)
  assertEquals("value", text.inherited.value)
  assertEquals(42, number.config.value)
  assertEquals(42, number.inherited.value)
  "OK"
}
