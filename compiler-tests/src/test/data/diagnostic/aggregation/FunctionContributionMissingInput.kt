// ENABLE_TOP_LEVEL_FUNCTION_INJECTION
// CONTRIBUTES_AS_INJECT
// RUN_PIPELINE_TILL: FIR2IR
// RENDER_IR_DIAGNOSTICS_FULL_TEXT
// Metro reports the missing NoteApi at the parameter that needs it.
class NoteApi
@ContributesIntoSet(AppScope::class)
fun notesSender(<!MISSING_BINDING!>api: NoteApi<!>): String = api.toString()

@DependencyGraph(AppScope::class)
interface Graph {
  val senders: Set<String>
}
