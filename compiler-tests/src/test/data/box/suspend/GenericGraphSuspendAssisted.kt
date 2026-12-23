// ENABLE_SUSPEND_PROVIDERS

class Input<T>

@AssistedInject
class Output<T>(val input: Input<T>, @Assisted val id: Int) {
  @AssistedFactory
  interface Factory<T> {
    suspend fun create(id: Int): Output<T>
  }
}

@DependencyGraph
interface Graph<T> {
  val factory: Output.Factory<T>

  @Provides suspend fun input(): Input<T> = Input()
}

fun box(): String = runBlocking {
  val factory = createGraph<Graph<String>>().factory
  val first = factory.create(1)
  val second = factory.create(2)
  assertEquals(1, first.id)
  assertEquals(2, second.id)
  assertNotSame(first.input, second.input)
  "OK"
}
