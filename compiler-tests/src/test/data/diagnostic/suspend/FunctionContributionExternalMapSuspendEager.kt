// ENABLE_TOP_LEVEL_FUNCTION_INJECTION
// CONTRIBUTES_AS_INJECT
// GENERATE_CONTRIBUTION_HINTS_IN_FIR
// ENABLE_SUSPEND_PROVIDERS
// RUN_PIPELINE_TILL: FIR2IR
// RENDER_IR_DIAGNOSTICS_FULL_TEXT
// A library's suspend map entry requires the app to request a map of suspend functions.
// MODULE: lib
package test

@ContributesIntoMap(AppScope::class)
@StringKey("notes")
suspend fun notesSender(): String = "notes"

// MODULE: main(lib)
@DependencyGraph(AppScope::class)
interface Graph {
  suspend fun <!MULTIBINDING_OVER_SUSPEND_BINDINGS!>senders<!>(): Map<String, String>
}
