// RENDER_DIAGNOSTICS_FULL_TEXT
// ENABLE_TOP_LEVEL_FUNCTION_INJECTION
// With contributesAsInject off, the function needs an explicit injection annotation.
@ContributesIntoSet(AppScope::class)
fun <!FUNCTION_INJECT_ERROR!>missingInject<!>(): String = "missing"
