// RENDER_DIAGNOSTICS_FULL_TEXT
// ENABLE_TOP_LEVEL_FUNCTION_INJECTION
// CONTRIBUTES_AS_INJECT

// Each map entry needs exactly one key on the function or the binding type argument.
<!MULTIBINDS_ERROR!>@ContributesIntoMap(AppScope::class)<!>
fun noKey(): String = "none"

@ContributesIntoMap(AppScope::class, binding<@StringKey("valid") String>())
@ContributesIntoMap(AppScope::class, binding<<!MULTIBINDS_ERROR!>CharSequence<!>>())
fun partiallyKeyed(): String = "partial"

@StringKey("one")
<!MULTIBINDS_ERROR!>@ClassKey(String::class)<!>
@ContributesIntoMap(AppScope::class)
fun twoFunctionKeys(): String = "function"

@StringKey("function")
@ContributesIntoMap(AppScope::class, binding<<!MULTIBINDS_ERROR!>@StringKey("type")<!> String>())
fun conflictingKeys(): String = "both"

@ContributesIntoMap(
  AppScope::class,
  binding<@StringKey("one") <!MULTIBINDS_ERROR!>@ClassKey(String::class)<!> String>(),
)
fun twoBindingKeys(): String = "binding"

// A map key on a function applies only to its map entry. A set element cannot have a key.
@ClassKey(value = String::class)
@ContributesIntoMap(AppScope::class)
@ContributesIntoSet(AppScope::class)
fun mixed(): String = "mixed"

@ContributesIntoSet(
  AppScope::class,
  binding = binding<<!MULTIBINDS_ERROR!>@StringKey("binding")<!> String>(),
)
fun keyed(): String = "value"
