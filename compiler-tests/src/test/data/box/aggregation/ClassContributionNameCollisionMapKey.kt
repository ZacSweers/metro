interface Sender

// These keys have the same String hash.
@ContributesIntoMap(AppScope::class, binding<@StringKey("Aa") Sender>())
@ContributesIntoMap(AppScope::class, binding<@StringKey("BB") Sender>())
@Inject class TextSender : Sender

@DependencyGraph(AppScope::class)
interface Graph {
  val senders: Map<String, Sender>
}

fun box(): String {
  assertEquals(setOf("Aa", "BB"), createGraph<Graph>().senders.keys)
  return "OK"
}
