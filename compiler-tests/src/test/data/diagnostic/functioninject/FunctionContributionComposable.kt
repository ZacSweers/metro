// RENDER_DIAGNOSTICS_FULL_TEXT
// ENABLE_TOP_LEVEL_FUNCTION_INJECTION
// CONTRIBUTES_AS_INJECT
// A composable function cannot contribute to a set.
// FILE: Composable.kt
package androidx.compose.runtime

@Target(AnnotationTarget.FUNCTION)
annotation class Composable

@Target(AnnotationTarget.CLASS)
annotation class Stable

@Target(AnnotationTarget.FUNCTION)
annotation class NonRestartableComposable

// FILE: Main.kt
import androidx.compose.runtime.Composable

@Composable
@ContributesIntoSet(AppScope::class)
fun <!FUNCTION_INJECT_ERROR!>render<!>(): String = "render"
