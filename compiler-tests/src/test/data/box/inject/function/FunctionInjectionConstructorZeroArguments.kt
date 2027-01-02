// ENABLE_TOP_LEVEL_FUNCTION_INJECTION

// Message() calls the original function even when its wrapper also takes no arguments.

@Inject
fun Message(): String = "OK"

@DependencyGraph
interface MessageGraph {
  val message: Message
}

fun box(): String {
  assertEquals("OK", Message())
  return createGraph<MessageGraph>().message.invoke()
}
