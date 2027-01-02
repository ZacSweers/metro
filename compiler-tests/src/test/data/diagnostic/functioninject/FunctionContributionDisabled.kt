// RENDER_DIAGNOSTICS_FULL_TEXT
// CONTRIBUTES_AS_INJECT
// Function contributions require top-level function injection even with contributesAsInject on.
@ContributesIntoSet(AppScope::class)
fun <!FUNCTION_INJECT_ERROR!>disabled<!>(): String = "disabled"
