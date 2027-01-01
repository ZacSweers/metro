// ENABLE_TOP_LEVEL_FUNCTION_INJECTION
// CONTRIBUTES_AS_INJECT
// GENERATE_CONTRIBUTION_HINTS_IN_FIR
// RUN_PIPELINE_TILL: FIR2IR
// RENDER_IR_DIAGNOSTICS_FULL_TEXT
// The graph error points back to the library function that needs NoteApi.
// MODULE: lib
package test

class NoteApi

@ContributesIntoSet(AppScope::class)
fun notesSender(api: NoteApi): String = api.toString()

// MODULE: main(lib)
@DependencyGraph(AppScope::class)
interface <!MISSING_BINDING!>Graph<!> {
  val senders: Set<String>
}
