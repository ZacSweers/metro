// ENABLE_TOP_LEVEL_FUNCTION_INJECTION

class Token
class Copy(val source: Token)

@Inject
fun Render(injected: Token, @Assisted token: Token, @Assisted copy: Copy = Copy(token)) = copy

@DependencyGraph
interface Graph {
  val render: Render
  @Provides fun token(): Token = Token()
}

fun box(): String {
  val render = createGraph<Graph>().render
  val source = Token()
  assertSame(source, render(source).source)

  val supplied = Copy(Token())
  assertSame(supplied, render(source, supplied))
  return "OK"
}
