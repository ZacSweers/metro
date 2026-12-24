class Token

interface Base<A> {
  @Provides fun token(): Token = Token()
}

@DependencyGraph
interface Parent<T> : Base<List<T>> {
  val child: Child
}

@GraphExtension
interface Child {
  val token: Provider<Token>
}

/** The child must use the parent's inherited receiver and keep the provider unscoped. */
fun box(): String {
  val provider = createGraph<Parent<String>>().child.token
  assertNotSame(provider(), provider())
  return "OK"
}
