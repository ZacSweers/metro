// ENABLE_TOP_LEVEL_FUNCTION_INJECTION
// CONTRIBUTES_AS_INJECT

// Metro uses both declared and inferred return types to choose the right set.

class NoteApi
class OutboxSender<T>(val api: NoteApi)

@ContributesIntoSet(AppScope::class)
internal fun notesSender(api: NoteApi): OutboxSender<*> = OutboxSender<String>(api)

@ContributesIntoSet(AppScope::class)
fun greeting() = "OK"

@DependencyGraph(AppScope::class)
interface NotesGraph {
  val messages: Set<String>
  val senders: Set<OutboxSender<*>>

  @DependencyGraph.Factory
  fun interface Factory {
    fun create(@Provides api: NoteApi): NotesGraph
  }
}

fun box(): String {
  val api = NoteApi()
  val graph = createGraphFactory<NotesGraph.Factory>().create(api)
  assertSame(api, graph.senders.single().api)
  return graph.messages.single()
}
