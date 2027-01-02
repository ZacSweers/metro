// ENABLE_SUSPEND_PROVIDERS
// ENABLE_TOP_LEVEL_FUNCTION_INJECTION
// LANGUAGE: +ContextParameters
// WITHOUT_RUNTIME_COROUTINES
// RUN_PIPELINE_TILL: FIR2IR
// RENDER_IR_DIAGNOSTICS_FULL_TEXT

// A library needs runtime-coroutines only when Metro supplies the SuspendLazy context parameter.
context(value: SuspendLazy<String>)
@Inject
fun <!MISSING_RUNTIME_COROUTINES!>message<!>(): String = value.toString()

context(@Assisted value: SuspendLazy<String>)
@Inject
fun assistedMessage(): String = value.toString()
