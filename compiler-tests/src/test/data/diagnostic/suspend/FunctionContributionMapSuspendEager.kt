// ENABLE_TOP_LEVEL_FUNCTION_INJECTION
// CONTRIBUTES_AS_INJECT
// ENABLE_SUSPEND_PROVIDERS
// RUN_PIPELINE_TILL: FIR2IR
// RENDER_IR_DIAGNOSTICS_FULL_TEXT
// Even a suspend graph method cannot request a suspend map entry as a plain String.
@ContributesIntoMap(AppScope::class)
@StringKey("notes")
suspend fun notesSender(): String = "notes"

@DependencyGraph(AppScope::class)
interface Graph {
  suspend fun <!MULTIBINDING_OVER_SUSPEND_BINDINGS!>senders<!>(): Map<String, String>
}
