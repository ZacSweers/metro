// RENDER_DIAGNOSTICS_FULL_TEXT
// ENABLE_TOP_LEVEL_FUNCTION_INJECTION
// CONTRIBUTES_AS_INJECT

// Metro checks bound types, duplicate entries and qualifiers on function contributions.
@ContributesIntoSet(AppScope::class, binding<<!AGGREGATION_ERROR!>List<Int><!>>())
fun wrongArgument(): List<String> = emptyList()

@StringKey("wrong")
@ContributesIntoMap(AppScope::class, binding<<!AGGREGATION_ERROR!>List<Int><!>>())
fun wrongType(): List<String> = emptyList()

@ContributesIntoSet(AppScope::class, binding<<!AGGREGATION_ERROR!>CharSequence<!>>())
fun maybeText(): String? = null

@ContributesIntoSet(AppScope::class, binding<<!AGGREGATION_ERROR!>Nothing<!>>())
fun invalidBinding(): String = "invalid"

// The same function cannot repeat a set binding or reuse a key in the same map.
<!AGGREGATION_ERROR!>@ContributesIntoSet(AppScope::class)<!>
<!AGGREGATION_ERROR!>@ContributesIntoSet(AppScope::class, binding<String>())<!>
fun duplicateSet(): String = "duplicate"

<!AGGREGATION_ERROR!>@ContributesIntoMap(AppScope::class, binding<@StringKey("one") String>())<!>
@ContributesIntoMap(AppScope::class, binding<@StringKey("two") String>())
<!AGGREGATION_ERROR!>@ContributesIntoMap(AppScope::class, binding<@StringKey("one") String>())<!>
fun duplicateMap(): String = "duplicate"

// Metro rejects provider types whether the function returns one or binds to one.
@ContributesIntoSet(AppScope::class, binding<<!INTRINSIC_BINDING_ERROR!>Provider<String><!>>())
fun provided(): Provider<String> = provider { "value" }

@StringKey("value")
@ContributesIntoMap(AppScope::class)
fun valueProvider(): <!INTRINSIC_BINDING_ERROR!>Provider<String><!> = provider { "value" }

@ContributesIntoSet(AppScope::class)
fun action(): <!INTRINSIC_BINDING_ERROR!>() -> String<!> = { "value" }

// Metro rejects multiple qualifiers on a function or on its bound type.
@Qualifier
@Target(AnnotationTarget.FUNCTION)
annotation class Blue

@ContributesIntoSet(AppScope::class)
<!BINDING_ERROR!>@Blue<!>
<!BINDING_ERROR!>@Named("red")<!>
fun value(): String = "value"

@Qualifier
@Target(AnnotationTarget.TYPE)
annotation class BlueType

@ContributesIntoSet(AppScope::class, binding<<!BINDING_ERROR!>@Named("red")<!> <!BINDING_ERROR!>@BlueType<!> String>())
fun boundValue(): String = "value"
