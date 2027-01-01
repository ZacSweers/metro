// MAX_GENERATED_CLASS_NAME_LENGTH: 96

interface Message

// These keys also collide after shortening the generated factory names.
@ContributesIntoMap(AppScope::class, binding<@StringKey("Aa") Message>())
@ContributesIntoMap(AppScope::class, binding<@StringKey("BB") Message>())
@Inject class MessageWithALongNameThatForcesShortening : Message

@DependencyGraph(AppScope::class)
interface Graph {
  val messages: Map<String, Message>
}

fun box(): String {
  assertEquals(setOf("Aa", "BB"), createGraph<Graph>().messages.keys)
  return "OK"
}
