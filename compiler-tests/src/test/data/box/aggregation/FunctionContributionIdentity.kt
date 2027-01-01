// ENABLE_TOP_LEVEL_FUNCTION_INJECTION
// CONTRIBUTES_AS_INJECT

// The set holds the exact sender returned by a single call to provideSender().

interface Sender<T>
interface TextSender : Sender<String>
class NoteSender : TextSender

class NoteApi {
  val sender = NoteSender()
  var calls = 0
}

@Inject
@ContributesIntoSet(AppScope::class, binding = binding<Sender<*>>())
fun provideSender(api: NoteApi): NoteSender {
  api.calls++
  return api.sender
}

@DependencyGraph(AppScope::class)
interface Graph {
  val senders: Set<Sender<*>>

  @DependencyGraph.Factory
  fun interface Factory {
    fun create(@Provides api: NoteApi): Graph
  }
}

fun box(): String {
  val api = NoteApi()
  val graph = createGraphFactory<Graph.Factory>().create(api)
  assertSame(api.sender, graph.senders.single())
  assertEquals(1, api.calls)
  return "OK"
}
