// ENABLE_TOP_LEVEL_FUNCTION_INJECTION
// CONTRIBUTES_AS_INJECT
// RUN_PIPELINE_TILL: FIR2IR
// RENDER_IR_DIAGNOSTICS_FULL_TEXT
// NoteApi depends on the set of senders, so passing it to notesSender() creates a cycle.
class Sender(val api: NoteApi)

@Inject class NoteApi(val senders: Set<Sender>)

@ContributesIntoSet(AppScope::class)
fun notesSender(api: NoteApi): Sender = Sender(api)

@DependencyGraph(AppScope::class)
interface <!GRAPH_DEPENDENCY_CYCLE!>Graph<!> {
  val senders: Set<Sender>
}
