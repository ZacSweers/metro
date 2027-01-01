// RENDER_DIAGNOSTICS_FULL_TEXT
// ENABLE_TOP_LEVEL_FUNCTION_INJECTION
// CONTRIBUTES_AS_INJECT
// LANGUAGE: +ContextParameters

// Metro checks the function's visibility, parameters and scope before adding it to a set.
class Container {
  @ContributesIntoSet(AppScope::class)
  fun <!FUNCTION_INJECT_ERROR!>member<!>(): String = "member"
}

@ContributesIntoSet(AppScope::class)
private fun <!FUNCTION_INJECT_ERROR!>hidden<!>(): String = "hidden"

fun outer(): String {
  @ContributesIntoSet(AppScope::class)
  fun <!FUNCTION_INJECT_ERROR!>nested<!>(): String = "nested"
  return nested()
}

// Contributed functions cannot use @Assisted parameters, receivers, or type parameters.
@ContributesIntoSet(AppScope::class)
fun assisted(@Assisted <!FUNCTION_INJECT_ERROR!>name<!>: String): String = name

@ContributesIntoSet(AppScope::class)
context(@Assisted <!FUNCTION_INJECT_ERROR!>name<!>: String)
fun assistedContext(): String = name

@ContributesIntoSet(AppScope::class)
fun <!FUNCTION_INJECT_ERROR!>String<!>.extension(): String = this

@ContributesIntoSet(AppScope::class)
fun <T> <!FUNCTION_INJECT_ERROR!>generic<!>(value: T): T = value

// @SingleIn cannot scope a contributed function.
<!FUNCTION_INJECT_ERROR!>@SingleIn(AppScope::class)<!>
@ContributesIntoSet(AppScope::class)
fun scopedValue(): String = "value"
