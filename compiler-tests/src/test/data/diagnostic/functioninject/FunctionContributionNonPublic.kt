// ENABLE_TOP_LEVEL_FUNCTION_INJECTION
// CONTRIBUTES_AS_INJECT
// NON_PUBLIC_CONTRIBUTION_SEVERITY: ERROR
// RENDER_DIAGNOSTICS_FULL_TEXT
// Strict visibility checks flag an internal function only when its scope is public.
@ContributesIntoSet(AppScope::class)
<!NON_PUBLIC_CONTRIBUTION_ERROR!>internal<!> fun hiddenSender(): String = "test"

internal class InternalScope

@ContributesIntoSet(InternalScope::class)
internal fun internalSender(): String = "internal"
