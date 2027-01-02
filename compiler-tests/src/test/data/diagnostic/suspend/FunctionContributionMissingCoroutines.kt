// ENABLE_SUSPEND_PROVIDERS
// ENABLE_TOP_LEVEL_FUNCTION_INJECTION
// CONTRIBUTES_AS_INJECT
// GENERATE_CONTRIBUTION_PROVIDERS: true
// WITHOUT_RUNTIME_COROUTINES
// RUN_PIPELINE_TILL: FIR2IR
// RENDER_IR_DIAGNOSTICS_FULL_TEXT

// Only the source function should report the missing coroutines runtime.
@ContributesIntoSet(AppScope::class)
fun <!MISSING_RUNTIME_COROUTINES!>plugin<!>(value: SuspendLazy<String>): String = value.toString()
