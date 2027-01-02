// ENABLE_TOP_LEVEL_FUNCTION_INJECTION
// RENDER_DIAGNOSTICS_FULL_TEXT

// An injected function needs a unique class name for its wrapper.

@Inject
fun <!FUNCTION_INJECT_ERROR!>label<!>(value: String): String = value

@Inject
fun label(value: Int): String = value.toString()

class Message

@Inject
fun <!FUNCTION_INJECT_ERROR!>message<!>(): String = "Hello"
