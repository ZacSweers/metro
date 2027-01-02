// RENDER_DIAGNOSTICS_FULL_TEXT
// ENABLE_TOP_LEVEL_FUNCTION_INJECTION
// CONTRIBUTES_AS_INJECT

// Suspend functions cannot contribute to sets and need suspend providers to contribute to maps.
@ContributesIntoSet(AppScope::class)
suspend fun <!FUNCTION_INJECT_ERROR!>setValue<!>(): String = "suspend"

@ContributesIntoMap(AppScope::class)
@StringKey("suspend")
suspend fun <!SUSPEND_PROVIDERS_NOT_ENABLED!>mapValue<!>(): String = "suspend"
