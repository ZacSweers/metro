class Token
class Copy(val source: Token)

@Inject
fun Render(token: Token, @Assisted copy: Copy = Copy(token)) = copy

fun box(): String {
  val source = Token()
  assertSame(source, Render(source).source)
  return "OK"
}
