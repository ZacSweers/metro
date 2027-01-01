// RENDER_DIAGNOSTICS_FULL_TEXT
// ENABLE_TOP_LEVEL_FUNCTION_INJECTION
// CONTRIBUTES_AS_INJECT
// LANGUAGE: +ContextParameters

// An unnamed assisted parameter should trigger only the contribution error.
@ContributesIntoSet(AppScope::class)
context(@Assisted <!FUNCTION_INJECT_ERROR!>_<!>: String)
fun value(): String = "value"
