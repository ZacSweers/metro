private var calls = 0

class Input<T>(val id: Int)

class Token(val first: Input<*>, val second: Input<*>, val label: String)

@DependencyGraph
interface Parent<T> {
  val child: Child

  @Provides fun input(): Input<T> = Input(++calls)
  @Provides fun label(): String = "parent"

  @Provides
  private fun token(first: Input<T>, second: Input<T>, label: String): Token =
    Token(first, second, label)
}

@GraphExtension
interface Child {
  val factory: Grandchild.Factory
}

@GraphExtension
interface Grandchild {
  val token: Provider<Token>

  @GraphExtension.Factory
  interface Factory {
    fun create(@Provides label: String): Grandchild
  }
}

fun box(): String {
  val factory = createGraph<Parent<String>>().child.factory
  val provider = factory.create("child").token
  assertEquals(0, calls)
  val first = provider()
  assertEquals("child", first.label)
  assertEquals(1, first.first.id)
  assertEquals(2, first.second.id)
  val second = provider()
  assertEquals(3, second.first.id)
  assertEquals(4, second.second.id)
  return "OK"
}
