// RENDER_DIAGNOSTICS_FULL_TEXT
// ENABLE_TOP_LEVEL_FUNCTION_INJECTION
// FUNCTION_INJECT_ANNOTATIONS_OVERRIDE: test/InjectFunction
// The configured @InjectFunction replaces @Inject for top-level functions.
package test

@Target(AnnotationTarget.FUNCTION)
annotation class InjectFunction

@Inject
@ContributesIntoSet(AppScope::class)
fun <!FUNCTION_INJECT_ERROR!>unconfigured<!>(): String = "unconfigured"

@InjectFunction
@ContributesIntoSet(AppScope::class)
fun configured(): String = "configured"
