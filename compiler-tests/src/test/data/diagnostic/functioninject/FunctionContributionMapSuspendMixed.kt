// RENDER_DIAGNOSTICS_FULL_TEXT
// ENABLE_TOP_LEVEL_FUNCTION_INJECTION
// ENABLE_SUSPEND_PROVIDERS
// CONTRIBUTES_AS_INJECT
// Metro rejects the extra set contribution on a valid suspend map entry.
@ContributesIntoMap(AppScope::class)
@ContributesIntoSet(AppScope::class)
@StringKey("suspend")
suspend fun <!FUNCTION_INJECT_ERROR!>mixed<!>(): String = "mixed"

@ContributesIntoMap(AppScope::class)
@StringKey("map")
suspend fun mapOnly(): String = "map"
