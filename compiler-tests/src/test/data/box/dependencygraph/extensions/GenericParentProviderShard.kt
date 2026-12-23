// ENABLE_GRAPH_SHARDING: true
// KEYS_PER_GRAPH_SHARD: 1

class Token(val input: Any)
class Input<T>

@DependencyGraph(AppScope::class)
interface Parent<T> {
  val filler: Int
  val input: Input<T>
  val child: Child

  @Provides @SingleIn(AppScope::class) fun filler(): Int = 1
  @Provides @SingleIn(AppScope::class) fun input(): Input<T> = Input()
  @Provides private fun token(input: Input<T>): Token = Token(input)
}

@GraphExtension
interface Child {
  val token: Provider<Token>
}

fun box(): String {
  val parent = createGraph<Parent<String>>()
  val provider = parent.child.token
  assertSame(parent.input, provider().input)
  assertNotSame(provider(), provider())
  return "OK"
}
