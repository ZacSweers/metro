// ENABLE_TOP_LEVEL_FUNCTION_INJECTION
// CONTRIBUTES_AS_INJECT

// Provider<NoteApi> breaks the cycle between NoteApi and the set of senders.

class Sender(val api: Provider<NoteApi>)

@Inject class NoteApi(val senders: Set<Sender>)

@ContributesIntoSet(AppScope::class)
fun notesSender(api: Provider<NoteApi>): Sender = Sender(api)

@DependencyGraph(AppScope::class)
interface Graph {
  val senders: Set<Sender>
}

fun box(): String {
  assertEquals(1, createGraph<Graph>().senders.single().api().senders.size)
  return "OK"
}
