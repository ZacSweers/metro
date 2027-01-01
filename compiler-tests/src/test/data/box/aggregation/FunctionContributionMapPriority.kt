// ENABLE_TOP_LEVEL_FUNCTION_INJECTION
// CONTRIBUTES_AS_INJECT

// Excluding the higher-priority function restores the class entry for the shared key.

interface Handler

@Inject
@StringKey("shared")
@ContributesIntoMap(AppScope::class, priority = 1)
class Original : Handler

object Replacement : Handler

@ContributesIntoMap(AppScope::class, binding = binding<@StringKey("shared") Handler>(), priority = 2)
@ContributesIntoMap(AppScope::class, binding = binding<@StringKey("second") Handler>())
@ContributesIntoMap(AppScope::class, binding = binding<@Named("other") @StringKey("shared") Handler>())
fun replacementHandler(): Replacement = Replacement

@DependencyGraph(AppScope::class)
interface Graph {
  val handlers: Map<String, Handler>
  @Named("other") val otherHandlers: Map<String, Handler>
}

@DependencyGraph(AppScope::class, excludes = [ReplacementHandler::class])
interface OriginalGraph {
  val handlers: Map<String, Handler>
}

fun box(): String {
  val graph = createGraph<Graph>()
  assertEquals(setOf("shared", "second"), graph.handlers.keys)
  assertSame(Replacement, graph.handlers.getValue("shared"))
  assertSame(Replacement, graph.handlers.getValue("second"))
  assertSame(Replacement, graph.otherHandlers.getValue("shared"))
  assertIs<Original>(createGraph<OriginalGraph>().handlers.getValue("shared"))
  return "OK"
}
