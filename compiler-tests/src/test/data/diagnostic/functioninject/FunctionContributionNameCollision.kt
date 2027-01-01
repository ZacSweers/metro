// RENDER_DIAGNOSTICS_FULL_TEXT
// ENABLE_TOP_LEVEL_FUNCTION_INJECTION
// CONTRIBUTES_AS_INJECT

// Overloads cannot share a generated class name, even when only one contributes to a set.
@ContributesIntoSet(AppScope::class)
fun <!FUNCTION_INJECT_ERROR!>overloaded<!>(value: String): String = value

@ContributesIntoSet(AppScope::class)
fun overloaded(value: Int): String = value.toString()

// The injected and contributed overloads would both generate a class named Label.
@Inject
fun <!FUNCTION_INJECT_ERROR!>label<!>(value: String): String = value

@ContributesIntoSet(AppScope::class)
fun label(value: Int): String = value.toString()
