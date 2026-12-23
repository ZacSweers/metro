// ENABLE_SUSPEND_PROVIDERS

// The factory holds one provider for both arguments. Each argument needs its own value.
private var calls = 0

@Inject
class Token {
  val id = ++calls
}

class Duo(val left: Token, val right: Token)

@BindingContainer
object Providers {
  @Provides suspend fun pair(left: Token, right: Token): Duo = Duo(left, right)
}

@DependencyGraph(bindingContainers = [Providers::class])
interface Graph {
  val pair: SuspendProvider<Duo>
}

fun box(): String {
  calls = 0
  val provider = createGraph<Graph>().pair
  assertEquals(0, calls)

  return runBlocking {
    val first = provider()
    assertNotSame(first.left, first.right)
    assertEquals(1, first.left.id)
    assertEquals(2, first.right.id)

    val second = provider()
    assertEquals(3, second.left.id)
    assertEquals(4, second.right.id)
    assertEquals(4, calls)
    "OK"
  }
}
