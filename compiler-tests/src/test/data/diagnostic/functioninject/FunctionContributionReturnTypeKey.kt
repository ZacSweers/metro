// ENABLE_TOP_LEVEL_FUNCTION_INJECTION
// CONTRIBUTES_AS_INJECT

// A key on the return type is invalid even if the binding already has a key.
@ContributesIntoMap(AppScope::class)
fun message(): <!MULTIBINDS_ERROR!>@StringKey("message")<!> String = "hello"

@ContributesIntoMap(AppScope::class, binding<@StringKey("label") CharSequence>())
fun label(): <!MULTIBINDS_ERROR!>@StringKey("other")<!> String = "label"
