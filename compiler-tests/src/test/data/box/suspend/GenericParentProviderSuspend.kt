// ENABLE_SUSPEND_PROVIDERS

private var calls = 0
private var closed = 0

class Input<T>
class Token(val input: Any)

interface Api {
  val token: Provider<Token>
}

@GraphExtension
interface Child : SuspendCloseableGraph, Api {
  @OnGraphClose suspend fun stop() { closed++ }
}

@GraphExtension
interface Reader : SuspendCloseableGraph {
  val sibling: SuspendProvider<Child>
  suspend fun alias(): Api
}

@DependencyGraph
interface Parent<T> : SuspendCloseableGraph {
  val child: Child
  val reader: Reader
  val direct: Api

  @Binds val Child.asApi: Api
  @Provides fun input(): Input<T> = Input()
  @Provides private fun token(input: Input<T>): Token {
    calls++
    return Token(input)
  }
}

fun box(): String = runBlocking {
  val parent = createGraph<Parent<String>>()
  val reader = parent.reader
  val sibling = reader.sibling
  val first = reader.alias()
  val second = sibling()
  assertEquals(0, calls)

  // Both children belong to the generic parent, even when requested through the reader.
  reader.close()
  assertEquals(0, closed)
  assertNotSame(first.token().input, second.token().input)
  assertEquals(2, calls)
  parent.close()
  assertEquals(2, closed)
  assertFailsWith<IllegalStateException> { sibling() }
  "OK"
}
