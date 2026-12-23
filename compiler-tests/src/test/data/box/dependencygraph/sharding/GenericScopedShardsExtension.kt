// ENABLE_GRAPH_SHARDING: true
// KEYS_PER_GRAPH_SHARD: 1

class Token
class Value(val token: Token)

@DependencyGraph(AppScope::class)
interface Parent<T> {
  val token: Token
  val value: Value
  val child: Child

  @Provides @SingleIn(AppScope::class) fun token(): Token = Token()
  @Provides @SingleIn(AppScope::class) fun value(token: Token): Value = Value(token)
}

@GraphExtension
interface Child {
  val token: Token
  val value: Value
}

fun box(): String {
  val parent = createGraph<Parent<String>>()
  val child = parent.child
  assertSame(parent.token, child.token)
  assertSame(parent.value, child.value)
  return "OK"
}
