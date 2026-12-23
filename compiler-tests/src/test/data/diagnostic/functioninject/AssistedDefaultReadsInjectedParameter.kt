// RENDER_DIAGNOSTICS_FULL_TEXT
// ENABLE_TOP_LEVEL_FUNCTION_INJECTION
// LANGUAGE: +ContextParameters

class Token
class Copy(val source: Token)

@Inject
fun Render(first: Token, second: Token, @Assisted <!FUNCTION_INJECT_ERROR!>copy<!>: Copy = Copy(second)) = copy

@Inject
context(token: Token)
fun Deferred(@Assisted <!FUNCTION_INJECT_ERROR!>read<!>: () -> Token = { token }) = read()

@Inject
fun Shadowed(token: Token, @Assisted copy: Copy = Token().let { token -> Copy(token) }) = copy

fun local() {
  @Inject fun RenderLocal(token: Token, @Assisted copy: Copy = Copy(token)) = copy
}
