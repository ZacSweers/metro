class Token(val value: Any?)

@DependencyGraph
interface Parent<T> {
  val child: Child.Factory<T>

  @Provides private fun token(input: T): Token = Token(input)
}

@GraphExtension
interface Child {
  val token: Provider<Token>

  @GraphExtension.Factory
  interface Factory<A> {
    fun make(@Provides value: A): Child
  }
}

fun box(): String {
  val string = createGraph<Parent<String>>().child.make("child").token
  assertEquals("child", string().value)
  val number = createGraph<Parent<Int>>().child.make(27).token
  assertEquals(27, number().value)
  return "OK"
}
