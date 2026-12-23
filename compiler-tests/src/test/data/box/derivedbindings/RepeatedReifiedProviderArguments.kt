// MODULE: lib
var calls = 0

@Inject
class Token {
  val id = ++calls
}

class Result<T>(val first: Token, val value: T, val second: Token, val lazy: Lazy<T>)

@BindingContainer
object Providers {
  // T and Token share a type only in the consumer. Each has its own provider slot.
  @Provides
  inline fun <reified T> result(first: Token, value: T, second: Token, lazy: Lazy<T>): Result<T> =
    Result(first, value, second, lazy)
}

// MODULE: main(lib)
@DependencyGraph(bindingContainers = [Providers::class])
interface Graph {
  val result: Provider<Result<Token>>
}

fun box(): String {
  calls = 0
  val provider = createGraph<Graph>().result
  assertEquals(0, calls)

  val result = provider()
  assertEquals(1, result.first.id)
  assertEquals(2, result.value.id)
  assertEquals(3, result.second.id)
  assertEquals(3, calls)
  assertEquals(4, result.lazy.value.id)
  assertEquals(5, provider().first.id)
  return "OK"
}
